package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.utils.ImageFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UploadStorageTest {
    private static final String SECRET = "GPS 31.2304N 121.4737E";
    /** 1x1 的有损 WebP */
    private static final byte[] WEBP = Base64.getDecoder().decode(
            "UklGRiQAAABXRUJQVlA4IBgAAAAwAQCdASoBAAEAAgA0JaQAA3AA/vuUAAA=");

    @TempDir
    Path directory;

    private UploadStorage storage;

    @BeforeEach
    void setUp() {
        storage = new UploadStorage(directory);
    }

    @Test
    void createsSmallerVersionsInTheSameFormat() throws IOException {
        String name = fileName(storage.save(encode(picture(1600, 900), "jpg")));

        assertTrue(name.matches("[0-9a-f-]{36}\\.jpg"), name);
        assertEquals(480, ImageIO.read(directory.resolve("480").resolve(name).toFile()).getWidth());
        assertEquals(1200, ImageIO.read(directory.resolve("1200").resolve(name).toFile()).getWidth());
        assertTrue(Files.size(directory.resolve("480").resolve(name)) < Files.size(directory.resolve(name)));
    }

    @Test
    void smallImagesReuseTheOriginal() throws IOException {
        byte[] data = encode(picture(300, 200), "png");
        String name = fileName(storage.save(data));

        assertArrayEquals(data, Files.readAllBytes(directory.resolve(name)));
        assertArrayEquals(data, Files.readAllBytes(directory.resolve("480").resolve(name)));
    }

    @Test
    void removesLocationFromPhotosButKeepsThemUpright() throws IOException {
        byte[] photo = withExif(encode(picture(600, 400), "jpg"), 6);
        assertTrue(contains(photo, SECRET));

        String url = storage.save(photo);
        byte[] saved = Files.readAllBytes(directory.resolve(fileName(url)));

        assertFalse(contains(saved, SECRET));
        // 方向 6 表示显示时要转 90 度，所以显示尺寸宽高对调
        ImageFile image = storage.read(url);
        assertEquals(400, image.width());
        assertEquals(600, image.height());
        assertArrayEquals(saved, ImageFile.parse(saved).data());
        assertEquals(600, ImageIO.read(directory.resolve(fileName(url)).toFile()).getWidth());
    }

    @Test
    void smallVersionsOfRotatedPhotosAreUpright() throws IOException {
        String name = fileName(storage.save(withExif(encode(picture(1600, 900), "jpg"), 6)));
        BufferedImage small = ImageIO.read(directory.resolve("480").resolve(name).toFile());

        assertEquals(480, small.getWidth());
        assertTrue(small.getHeight() > small.getWidth());
    }

    @Test
    void removesTextAndTrailingDataFromPng() throws IOException {
        byte[] png = encode(picture(40, 30), "png");
        ByteArrayOutputStream dirty = new ByteArrayOutputStream();
        dirty.write(png, 0, 33);
        dirty.writeBytes(pngChunk("tEXt", ("Comment\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1)));
        dirty.write(png, 33, png.length - 33);
        dirty.writeBytes(SECRET.getBytes(StandardCharsets.US_ASCII));

        assertArrayEquals(png, ImageFile.parse(dirty.toByteArray()).data());
    }

    @Test
    void readsWebpAndGifSizes() throws IOException {
        ImageFile webp = ImageFile.parse(WEBP);
        assertEquals(1, webp.width());
        assertArrayEquals(WEBP, webp.data());

        ImageFile gif = ImageFile.parse(encode(picture(31, 17), "gif"));
        assertEquals(31, gif.width());
        assertEquals(17, gif.height());
        assertTrue(storage.save(WEBP).endsWith(".webp"));
    }

    @Test
    void rejectsAnythingThatIsNotACompleteImage() {
        assertEquals("仅支持 JPG、PNG、GIF 或 WebP 图片", messageFor("<svg><script/></svg>".getBytes()));
        assertEquals("图片文件已损坏，无法读取", messageFor(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16}));
        assertEquals("图片不能超过 5MB", messageFor(new byte[(int) UploadStorage.MAX_BYTES + 1]));
        assertEquals("请选择要上传的图片", messageFor(new byte[0]));
    }

    @Test
    void rejectsImagesWithAnAbsurdNumberOfPixels() throws IOException {
        byte[] png = encode(picture(10, 10), "png");
        // 只改文件头里声明的尺寸：30000 x 30000
        for (int offset : new int[]{16, 20}) {
            png[offset + 2] = 0x75;
            png[offset + 3] = 0x30;
        }

        assertTrue(messageFor(png).startsWith("图片尺寸过大"));
    }

    @Test
    void preparesExistingFilesOnlyOnce() throws IOException {
        String name = "11111111-1111-1111-1111-111111111111.jpg";
        Files.write(directory.resolve(name), withExif(encode(picture(900, 600), "jpg"), 1));
        Files.writeString(directory.resolve("readme.txt"), "不处理");

        assertEquals(1, storage.prepareExisting());
        assertFalse(contains(Files.readAllBytes(directory.resolve(name)), SECRET));
        assertTrue(Files.exists(directory.resolve("480").resolve(name)));
        assertEquals(0, storage.prepareExisting());
    }

    @Test
    void onlyReadsFilesItCreated() {
        assertNull(storage.read("/uploads/../secret.png"));
        assertNull(storage.read("https://example.com/a.png"));
        assertNull(storage.read("/uploads/22222222-2222-2222-2222-222222222222.png"));
    }

    private String messageFor(byte[] data) {
        return assertThrows(BusinessException.class, () -> storage.save(data)).getMessage();
    }

    private static String fileName(String url) {
        assertTrue(url.startsWith("/uploads/"), url);
        return url.substring("/uploads/".length());
    }

    private static BufferedImage picture(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setPaint(new GradientPaint(0, 0, Color.BLUE, width, height, Color.YELLOW));
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    /** 在文件头后插入带方向和“拍摄地点”文字的 EXIF（小端序），并在末尾拼上多余数据 */
    private static byte[] withExif(byte[] jpeg, int orientation) {
        ByteArrayOutputStream exif = new ByteArrayOutputStream();
        exif.writeBytes(new byte[]{'E', 'x', 'i', 'f', 0, 0, 'I', 'I', 42, 0, 8, 0, 0, 0, 1, 0,
                0x12, 0x01, 3, 0, 1, 0, 0, 0, (byte) orientation, 0, 0, 0, 0, 0, 0, 0});
        exif.writeBytes(SECRET.getBytes(StandardCharsets.US_ASCII));
        int length = exif.size() + 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length});
        out.writeBytes(exif.toByteArray());
        out.write(jpeg, 2, jpeg.length - 2);
        out.writeBytes(SECRET.getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    private static byte[] pngChunk(String type, byte[] body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeInt(out, body.length);
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        out.writeBytes(name);
        out.writeBytes(body);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(body);
        writeInt(out, (int) crc.getValue());
        return out.toByteArray();
    }

    private static void writeInt(ByteArrayOutputStream out, int value) {
        out.write(value >>> 24);
        out.write(value >>> 16);
        out.write(value >>> 8);
        out.write(value);
    }

    private static boolean contains(byte[] data, String text) {
        return new String(data, StandardCharsets.ISO_8859_1).contains(text);
    }
}
