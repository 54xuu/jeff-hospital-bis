package com.jeff.bis.hospital.storage;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;

/**
 * 医院 Logo 本地存储。
 *
 * <p>文件写在 {@code ${bis.upload.dir}/hospital-logo/{医院ID}.{png|jpg|webp}}，
 * 数据库只保存公开访问地址；离线内网部署不依赖对象存储或 CDN。
 */
@Component
public class HospitalLogoStorage {

    /** 单张 Logo 上限 2MB */
    private static final long MAX_SIZE = 2 * 1024 * 1024L;

    private static final List<String> EXTENSIONS = List.of("png", "jpg", "jpeg", "webp");

    private final Path root;

    public HospitalLogoStorage(@Value("${bis.upload.dir:./data/upload}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("hospital-logo");
    }

    /**
     * 保存 Logo，返回公开访问地址。
     *
     * @throws BizException 文件为空、超过 2MB 或不是 PNG/JPG/WEBP
     */
    public StoredLogo save(Long hospitalId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择要上传的 Logo 图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Logo 图片不能超过 2MB");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new BizException(ErrorCode.BIZ_ERROR, "Logo 读取失败，请重试");
        }
        String extension = detectExtension(content);
        if (extension == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Logo 只支持 PNG、JPG、WEBP 格式");
        }
        try {
            Files.createDirectories(root);
            delete(hospitalId);
            Files.write(root.resolve(hospitalId + "." + extension), content,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ex) {
            throw new BizException(ErrorCode.BIZ_ERROR, "Logo 保存失败，请检查上传目录权限");
        }
        return new StoredLogo("/api/public/hospital-logo/" + hospitalId);
    }

    /**
     * 读取 Logo；不存在返回 {@code null}。
     */
    public LogoFile load(Long hospitalId) {
        for (String extension : EXTENSIONS) {
            Path path = root.resolve(hospitalId + "." + extension);
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                return new LogoFile(Files.readAllBytes(path), contentType(extension),
                        Files.getLastModifiedTime(path).toInstant());
            } catch (IOException ex) {
                throw new BizException(ErrorCode.BIZ_ERROR, "Logo 读取失败，请重试");
            }
        }
        return null;
    }

    /**
     * 删除该医院的全部 Logo 文件；不存在时静默跳过。
     */
    public void delete(Long hospitalId) {
        for (String extension : EXTENSIONS) {
            try {
                Files.deleteIfExists(root.resolve(hospitalId + "." + extension));
            } catch (IOException ignored) {
                // 删除失败不阻断主流程：重新上传会覆盖，磁盘残留不影响业务
            }
        }
    }

    /**
     * 用文件头判断真实格式，避免只信任扩展名或 Content-Type。
     */
    private static String detectExtension(byte[] content) {
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89
                && content[1] == 'P' && content[2] == 'N' && content[3] == 'G'
                && (content[4] & 0xFF) == 0x0D && (content[5] & 0xFF) == 0x0A
                && (content[6] & 0xFF) == 0x1A && (content[7] & 0xFF) == 0x0A) {
            return "png";
        }
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (content.length >= 12
                && content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static String contentType(String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }

    /** 保存结果：对外公开地址 */
    public record StoredLogo(String publicUrl) {
    }

    /** 读取结果：图片字节、Content-Type 与最后修改时间 */
    public record LogoFile(byte[] content, String contentType, Instant lastModified) {
    }
}
