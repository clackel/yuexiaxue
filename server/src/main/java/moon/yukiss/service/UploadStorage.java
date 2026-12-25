package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.utils.ImageFile;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 保存上传的图片，并生成 480 / 1200 宽的小图放在同名子目录中（uploads/480/xxx.jpg）。
 * 文件名由服务端生成（UUID + 扩展名），类型以文件头为准，拍摄地点等附加信息在保存前去掉。
 */
@Service
public class UploadStorage {
    public static final String URL_PREFIX = "/uploads/";
    public static final List<Integer> WIDTHS = List.of(480, 1200);
    public static final long MAX_BYTES = 5 * 1024 * 1024;
    static final String FILE_NAME = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(?:jpg|png|gif|webp)";
    static final Pattern MANAGED_FILE = Pattern.compile("^" + FILE_NAME + "$");
    /** 压缩得很小、像素却极多的图片会在解码时耗尽内存 */
    private static final long MAX_PIXELS = 40_000_000;
    private static final double JPEG_QUALITY = 0.82;
    private static final Logger log = LoggerFactory.getLogger(UploadStorage.class);

    private final Path directory;
    /** 解码大图很占内存，一次只处理一张 */
    private final Semaphore resizing = new Semaphore(1);

    @Autowired
    public UploadStorage(@Value("${app.upload.dir}") String directory) {
        this(Paths.get(directory).toAbsolutePath().normalize());
    }

    public UploadStorage(Path directory) {
        this.directory = directory;
    }

    public Path directory() {
        return directory;
    }

    /** 保存图片并返回站内地址，例如 /uploads/xxx.jpg */
    public String save(byte[] data) throws IOException {
        if (data == null || data.length == 0) {
            throw new BusinessException("请选择要上传的图片");
        }
        if (data.length > MAX_BYTES) {
            throw new BusinessException("图片不能超过 5MB");
        }
        ImageFile image = ImageFile.parse(data);
        if ((long) image.width() * image.height() > MAX_PIXELS) {
            throw new BusinessException("图片尺寸过大，请缩小到 4000 万像素以内");
        }
        String fileName = UUID.randomUUID() + image.extension();
        Files.createDirectories(directory);
        Files.write(directory.resolve(fileName), image.data());
        createVariants(fileName, image);
        return URL_PREFIX + fileName;
    }

    /** 站内图片的显示尺寸；外链或读不出来时返回 null */
    public ImageFile read(String url) {
        String fileName = managedFileName(url);
        if (fileName == null) {
            return null;
        }
        try {
            return ImageFile.parse(Files.readAllBytes(directory.resolve(fileName)));
        } catch (IOException | BusinessException ex) {
            return null;
        }
    }

    public static boolean isManagedUrl(String url) {
        return managedFileName(url) != null;
    }

    public void delete(String fileName) throws IOException {
        Files.deleteIfExists(directory.resolve(fileName));
        for (int width : WIDTHS) {
            Files.deleteIfExists(variant(fileName, width));
        }
    }

    /** 给还没有小图的旧图片补上小图，同时清掉它们的附加信息；返回处理的张数 */
    public int prepareExisting() throws IOException {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        int prepared = 0;
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)).toList()) {
                String fileName = file.getFileName().toString();
                if (!MANAGED_FILE.matcher(fileName).matches()
                        || WIDTHS.stream().allMatch(width -> Files.exists(variant(fileName, width)))) {
                    continue;
                }
                try {
                    byte[] data = Files.readAllBytes(file);
                    ImageFile image = ImageFile.parse(data);
                    if (!Arrays.equals(data, image.data())) {
                        replace(file, image.data());
                    }
                    createVariants(fileName, image);
                    prepared++;
                } catch (BusinessException ex) {
                    log.warn("Skipped unreadable upload {}", fileName);
                }
            }
        }
        return prepared;
    }

    private void replace(Path file, byte[] data) throws IOException {
        FileTime modified = Files.getLastModifiedTime(file);
        Path temporary = Files.createTempFile(directory, "clean-", ".tmp");
        Files.write(temporary, data);
        Files.setLastModifiedTime(temporary, modified);
        // 临时文件默认只有本人可读，换回原来的权限
        try {
            Files.setPosixFilePermissions(temporary, Files.getPosixFilePermissions(file));
        } catch (UnsupportedOperationException ex) {
            // Windows 没有 POSIX 权限
        }
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** 小图失败不影响上传：访问时会直接返回原图 */
    private void createVariants(String fileName, ImageFile image) {
        for (int width : WIDTHS) {
            try {
                Path target = variant(fileName, width);
                Files.createDirectories(target.getParent());
                byte[] resized = resize(image, width);
                if (resized == null) {
                    link(directory.resolve(fileName), target);
                } else {
                    Files.write(target, resized);
                }
            } catch (IOException | RuntimeException ex) {
                log.warn("Could not create the {}px version of {}", width, fileName, ex);
            }
        }
    }

    /** 原图已经够小、是动图，或缩小后反而更大时返回 null，表示直接用原图 */
    private byte[] resize(ImageFile image, int width) throws IOException {
        boolean resizable = ".jpg".equals(image.extension()) || ".png".equals(image.extension());
        if (!resizable || image.width() <= width) {
            return null;
        }
        resizing.acquireUninterruptibly();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(new ByteArrayInputStream(image.data()))
                    .width(width)
                    .outputFormat(image.extension().substring(1))
                    .outputQuality(JPEG_QUALITY)
                    .toOutputStream(out);
            return out.size() < image.data().length ? out.toByteArray() : null;
        } finally {
            resizing.release();
        }
    }

    /** 硬链接不占额外空间；文件系统不支持时退回复制 */
    private void link(Path source, Path target) throws IOException {
        Files.deleteIfExists(target);
        try {
            Files.createLink(target, source);
        } catch (IOException | UnsupportedOperationException ex) {
            Files.copy(source, target);
        }
    }

    private Path variant(String fileName, int width) {
        return directory.resolve(String.valueOf(width)).resolve(fileName);
    }

    private static String managedFileName(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            return null;
        }
        String fileName = url.substring(URL_PREFIX.length());
        return MANAGED_FILE.matcher(fileName).matches() ? fileName : null;
    }
}
