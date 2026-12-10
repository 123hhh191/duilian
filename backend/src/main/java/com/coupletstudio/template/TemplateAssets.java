package com.coupletstudio.template;

import com.coupletstudio.web.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** 按内容摘要保存私有 PNG，历史版本可以引用同一份不可变素材。 */
@Component
public class TemplateAssets {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final byte[] PNG_HEADER = {(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82};
    private final Path root;

    public TemplateAssets(@Value("${COUPLET_TEMPLATE_ASSET_DIR:couplet-assets.local}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public Stored store(MultipartFile upload, int width, int height) {
        if (upload.isEmpty() || upload.getSize() > MAX_BYTES) throw invalid(width, height);
        byte[] content;
        try (var stream = upload.getInputStream()) {
            content = stream.readNBytes(MAX_BYTES + 1);
            if (content.length > MAX_BYTES || !matchesPng(content, width, height) || decode(content) == null) {
                throw invalid(width, height);
            }
        } catch (IOException error) {
            throw invalid(width, height);
        }

        byte[] digest = sha256(content);
        String key = HexFormat.of().formatHex(digest) + ".png";
        Path file = assetPath(key);
        try {
            Files.createDirectories(root);
            if (!Files.exists(file)) {
                Path temporary = Files.createTempFile(root, "upload-", ".tmp");
                try {
                    Files.write(temporary, content);
                    try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE); }
                    catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }
            return new Stored(key, digest);
        } catch (IOException error) {
            throw unavailable();
        }
    }

    public BufferedImage open(String key, byte[] digest, int width, int height) {
        try (var stream = Files.newInputStream(assetPath(key))) {
            byte[] content = stream.readNBytes(MAX_BYTES + 1);
            if (content.length > MAX_BYTES || !matchesPng(content, width, height) || !MessageDigest.isEqual(sha256(content), digest)) {
                throw unavailable();
            }
            var image = decode(content);
            if (image == null) throw unavailable();
            return image;
        } catch (IOException error) {
            throw unavailable();
        }
    }

    private Path assetPath(String key) {
        if (key == null || !key.matches("[a-f0-9]{64}\\.png")) throw unavailable();
        return root.resolve(key);
    }

    // 解码前核对文件签名和 IHDR，避免用超大像素的 PNG 消耗渲染内存。
    private static boolean matchesPng(byte[] content, int width, int height) {
        return content.length >= 24 && Arrays.equals(content, 0, PNG_HEADER.length, PNG_HEADER, 0, PNG_HEADER.length)
                && ByteBuffer.wrap(content).getInt(16) == width && ByteBuffer.wrap(content).getInt(20) == height;
    }

    private static BufferedImage decode(byte[] content) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(content));
    }

    private static byte[] sha256(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException error) { throw new IllegalStateException("Missing SHA-256 provider", error); }
    }

    private static ApiException invalid(int width, int height) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_TEMPLATE_ASSET",
                "请上传不超过 8 MB 的 " + width + " × " + height + " PNG 底图。");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TEMPLATE_ASSET_UNAVAILABLE", "模板素材暂时无法读取或保存。");
    }

    public record Stored(String key, byte[] sha256) {}
}
