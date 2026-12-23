package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.utils.AliOssUtil;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Tag(name = "通用图片上传")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping({"/admin/common", "/api/common"})
@Slf4j
public class CommonController {

    /** 只允许图片，防止上传可执行文件/脚本 */
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif");

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".gif");

    /** 单文件最大 5MB */
    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    private final AliOssUtil aliOssUtil;

    public CommonController(AliOssUtil aliOssUtil) {
        this.aliOssUtil = aliOssUtil;
    }

    @Operation(summary = "上传图片到阿里云 OSS", description = "通过 file 字段提交图片，单张不超过 5 MB。返回可用于设置头像等场景的图片地址。")
    @PostMapping("/upload")
    public Result<String> upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.DIET_IMAGE_REQUIRED);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ErrorCode.IMAGE_TOO_LARGE);
        }

        String contentType = file.getContentType();
        if (contentType == null
                || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }
        String extension = originalFilename
                .substring(originalFilename.lastIndexOf('.'))
                .toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }

        log.info("上传图片：{}，{} 字节", originalFilename, file.getSize());
        try {
            String randomString = UUID.randomUUID() + extension;
            String filePath = aliOssUtil.upload(file.getBytes(), randomString);
            return Result.success(filePath);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
