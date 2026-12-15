package com.park.om.service;

import com.park.om.common.ResultCode;
import com.park.om.common.exception.BusinessException;
import com.park.om.vo.UploadVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 文件上传服务
 * <p>
 * 安全约束：
 * <ul>
 *   <li>只允许 5MB 以内的 jpg / png / gif / webp；</li>
 *   <li>不信任扩展名与 Content-Type，按文件头魔数判定真实类型；</li>
 *   <li>存储名由 UUID 生成，原始文件名只用于返回展示，永不参与路径拼接；</li>
 *   <li>写入前对最终路径做规范化并校验仍在上传根目录内，防路径穿越；</li>
 *   <li>返回相对 URL（/api/files/...），不暴露服务器绝对路径。</li>
 * </ul>
 *
 * <p><b>附件删除策略</b>：工单删除是逻辑删除，物理文件一律保留。
 * 工单的图片字段是逗号分隔的 URL 列表，同一文件可能被多张工单引用，
 * 因此不做「删工单即删文件」，避免误删仍被其他业务引用的附件。
 */
@Slf4j
@Service
public class FileUploadService {

    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    /** 魔数签名 -> 规范扩展名 */
    private static final Map<String, String> MAGIC = new LinkedHashMap<>();

    static {
        MAGIC.put("FFD8FF", "jpg");
        MAGIC.put("89504E470D0A1A0A", "png");
        MAGIC.put("47494638", "gif");
        MAGIC.put("52494646", "webp");
    }

    @Value("${park.upload.path:./uploads}")
    private String uploadPath;

    @Value("${park.upload.url-prefix:/api/files}")
    private String urlPrefix;

    public UploadVO upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "图片不能超过 5MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "读取上传文件失败");
        }

        String ext = detectType(bytes);
        if (ext == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "只支持 jpg / png / gif / webp 格式的图片");
        }

        String month = LocalDate.now().format(MONTH_FMT);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        try {
            Path baseDir = Paths.get(uploadPath).toAbsolutePath().normalize();
            Path dir = baseDir.resolve(month).normalize();
            // 目录必须仍在根目录内
            if (!dir.startsWith(baseDir)) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "上传目录非法");
            }
            Files.createDirectories(dir);

            Path target = dir.resolve(fileName).normalize();
            if (!target.startsWith(baseDir)) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文件路径非法");
            }
            Files.write(target, bytes);
        } catch (IOException e) {
            log.error("保存上传文件失败", e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "保存文件失败，请稍后重试");
        }

        UploadVO vo = new UploadVO();
        vo.setUrl(urlPrefix + "/" + month + "/" + fileName);
        vo.setOriginalName(sanitizeName(file.getOriginalFilename()));
        vo.setSize(file.getSize());
        vo.setContentType("image/" + ("jpg".equals(ext) ? "jpeg" : ext));
        return vo;
    }

    /**
     * 按文件头判断真实类型，判断不出返回 null
     */
    private String detectType(byte[] bytes) {
        if (bytes == null || bytes.length < 12) {
            return null;
        }
        String head = toHex(bytes, 12);
        if (head.startsWith("FFD8FF")) {
            return "jpg";
        }
        if (head.startsWith("89504E470D0A1A0A")) {
            return "png";
        }
        if (head.startsWith("47494638")) {
            return "gif";
        }
        // WEBP: "RIFF" + 4 字节长度 + "WEBP"
        if (head.startsWith("52494646") && head.substring(16, 24).equals("57454250")) {
            return "webp";
        }
        return null;
    }

    private String toHex(byte[] bytes, int len) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(len, bytes.length); i++) {
            sb.append(String.format("%02X", bytes[i]));
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }

    /** 原始文件名只用于展示，去掉路径分隔符与控制字符 */
    private String sanitizeName(String name) {
        if (name == null) {
            return null;
        }
        String cleaned = name.replace("\\", "/");
        int idx = cleaned.lastIndexOf('/');
        if (idx >= 0) {
            cleaned = cleaned.substring(idx + 1);
        }
        cleaned = cleaned.replaceAll("[\\p{Cntrl}]", "");
        return cleaned.length() > 100 ? cleaned.substring(cleaned.length() - 100) : cleaned;
    }
}
