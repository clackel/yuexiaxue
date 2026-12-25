package moon.yukiss.utils;

import moon.yukiss.common.BusinessException;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

/**
 * 解析一张图片：识别格式、读出显示尺寸，并去掉拍摄地点等附加信息（EXIF、XMP、文本块）。
 * 只删除元数据段，不重新压缩，画质不变。JPG 的旋转方向会保留，否则手机照片会倒过来。
 */
public record ImageFile(byte[] data, String extension, int width, int height) {
    private static final Set<String> PNG_METADATA = Set.of("eXIf", "tEXt", "zTXt", "iTXt", "tIME");

    public static ImageFile parse(byte[] data) {
        String extension = ImageTypes.detectExtension(data);
        if (extension == null) {
            throw new BusinessException("仅支持 JPG、PNG、GIF 或 WebP 图片");
        }
        try {
            ImageFile image = switch (extension) {
                case ".jpg" -> parseJpeg(data);
                case ".png" -> parsePng(data);
                case ".webp" -> parseWebp(data);
                default -> new ImageFile(data, extension, u16le(data, 6), u16le(data, 8));
            };
            if (image.width > 0 && image.height > 0) {
                return image;
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException ex) {
            // 落到下面统一报错
        }
        throw new BusinessException("图片文件已损坏，无法读取");
    }

    private static ImageFile parseJpeg(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 2);
        int width = 0;
        int height = 0;
        int orientation = 1;
        boolean orientationWritten = false;
        int pos = 2;
        while (true) {
            if (u8(data, pos) != 0xFF) {
                throw new IllegalArgumentException("not a marker");
            }
            int marker = u8(data, pos + 1);
            if (marker == 0xFF) {
                pos++;
                continue;
            }
            if (marker == 0xD9) {
                // 图像到此结束；后面可能拼着动态照片的视频等内容，一并丢弃
                out.write(data, pos, 2);
                break;
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                out.write(data, pos, 2);
                pos += 2;
                continue;
            }
            int end = pos + 2 + u16(data, pos + 2);
            if (end > data.length) {
                throw new IllegalArgumentException("truncated segment");
            }
            if (marker == 0xE1 && matches(data, pos + 4, "Exif\0\0")) {
                orientation = exifOrientation(data, pos + 10, end);
            }
            boolean isFrameHeader = marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (isFrameHeader) {
                height = u16(data, pos + 5);
                width = u16(data, pos + 7);
            }
            if (keepJpegSegment(data, marker, pos)) {
                if (marker < 0xE0 && !orientationWritten) {
                    orientationWritten = true;
                    if (orientation > 1) {
                        out.writeBytes(orientationSegment(orientation));
                    }
                }
                out.write(data, pos, end - pos);
            }
            pos = end;
            if (marker == 0xDA) {
                // 扫描数据里 FF 后面跟 00 或 D0-D7 都不是新的段
                int start = pos;
                while (u8(data, pos) != 0xFF || u8(data, pos + 1) == 0x00
                        || (u8(data, pos + 1) >= 0xD0 && u8(data, pos + 1) <= 0xD7)) {
                    pos++;
                }
                out.write(data, start, pos - start);
            }
        }
        // 5-8 表示显示时要转 90 度，宽高对调
        return orientation >= 5
                ? new ImageFile(out.toByteArray(), ".jpg", height, width)
                : new ImageFile(out.toByteArray(), ".jpg", width, height);
    }

    /** 保留 JFIF、ICC 色彩配置和 Adobe 色彩标记，其余 APPn 与注释都去掉 */
    private static boolean keepJpegSegment(byte[] data, int marker, int pos) {
        if (marker == 0xE2) {
            return matches(data, pos + 4, "ICC_PROFILE");
        }
        if (marker >= 0xE1 && marker <= 0xEF) {
            return marker == 0xEE;
        }
        return marker != 0xFE;
    }

    private static int exifOrientation(byte[] data, int tiff, int end) {
        try {
            boolean little = u8(data, tiff) == 'I';
            int ifd = tiff + (int) number(data, tiff + 4, 4, little);
            int count = (int) number(data, ifd, 2, little);
            for (int i = 0; i < count; i++) {
                int entry = ifd + 2 + i * 12;
                if (entry + 12 > end) {
                    break;
                }
                if (number(data, entry, 2, little) == 0x0112) {
                    int value = (int) number(data, entry + 8, 2, little);
                    return value >= 1 && value <= 8 ? value : 1;
                }
            }
        } catch (IndexOutOfBoundsException ex) {
            // EXIF 本身坏了就当没有方向信息
        }
        return 1;
    }

    /** 只含“方向”一项的 EXIF 段 */
    private static byte[] orientationSegment(int orientation) {
        return new byte[]{
                (byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0,
                'M', 'M', 0, 42, 0, 0, 0, 8,
                0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0,
                0, 0, 0, 0
        };
    }

    private static ImageFile parsePng(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 8);
        int width = (int) number(data, 16, 4, false);
        int height = (int) number(data, 20, 4, false);
        int pos = 8;
        while (true) {
            long length = number(data, pos, 4, false);
            String type = new String(data, pos + 4, 4, StandardCharsets.US_ASCII);
            long end = pos + 12 + length;
            if (end > data.length) {
                throw new IllegalArgumentException("truncated chunk");
            }
            if (!PNG_METADATA.contains(type)) {
                out.write(data, pos, (int) (end - pos));
            }
            if ("IEND".equals(type)) {
                return new ImageFile(out.toByteArray(), ".png", width, height);
            }
            pos = (int) end;
        }
    }

    private static ImageFile parseWebp(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 12);
        int width = 0;
        int height = 0;
        int pos = 12;
        int limit = (int) Math.min(data.length, 8 + number(data, 4, 4, true));
        while (pos + 8 <= limit) {
            String type = new String(data, pos, 4, StandardCharsets.US_ASCII);
            long length = number(data, pos + 4, 4, true);
            long end = pos + 8 + length + (length & 1);
            if (pos + 8 + length > data.length) {
                throw new IllegalArgumentException("truncated chunk");
            }
            int body = pos + 8;
            if ("VP8X".equals(type)) {
                width = 1 + (int) number(data, body + 4, 3, true);
                height = 1 + (int) number(data, body + 7, 3, true);
            } else if (width == 0 && "VP8 ".equals(type)) {
                width = u16le(data, body + 6) & 0x3FFF;
                height = u16le(data, body + 8) & 0x3FFF;
            } else if (width == 0 && "VP8L".equals(type)) {
                long bits = number(data, body + 1, 4, true);
                width = 1 + (int) (bits & 0x3FFF);
                height = 1 + (int) ((bits >> 14) & 0x3FFF);
            }
            if (!"EXIF".equals(type) && !"XMP ".equals(type)) {
                byte[] chunk = Arrays.copyOfRange(data, pos, (int) end);
                if ("VP8X".equals(type)) {
                    chunk[8] &= ~0x0C; // 清掉“含有 EXIF / XMP”的标记
                }
                out.writeBytes(chunk);
            }
            pos = (int) end;
        }
        byte[] result = out.toByteArray();
        int size = result.length - 8;
        for (int i = 0; i < 4; i++) {
            result[4 + i] = (byte) (size >>> (8 * i));
        }
        return new ImageFile(result, ".webp", width, height);
    }

    private static boolean matches(byte[] data, int pos, String text) {
        for (int i = 0; i < text.length(); i++) {
            if (pos + i >= data.length || data[pos + i] != (byte) text.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static int u8(byte[] data, int pos) {
        return data[pos] & 0xFF;
    }

    private static int u16(byte[] data, int pos) {
        return (int) number(data, pos, 2, false);
    }

    private static int u16le(byte[] data, int pos) {
        return (int) number(data, pos, 2, true);
    }

    private static long number(byte[] data, int pos, int bytes, boolean littleEndian) {
        long value = 0;
        for (int i = 0; i < bytes; i++) {
            value = (value << 8) | u8(data, littleEndian ? pos + bytes - 1 - i : pos + i);
        }
        return value;
    }
}
