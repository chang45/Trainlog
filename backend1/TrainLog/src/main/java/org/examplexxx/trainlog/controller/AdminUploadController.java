package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.utils.TrainingExerciseMediaUtil;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

/**
 * 管理员：视频上传（教学视频，上传到 OSS）。
 */
@Tag(name = "管理员 · 教学视频上传")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/admin/upload")
public class AdminUploadController {

    /** 允许的视频类型 */
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "video/mp4", "video/webm", "video/ogg", "video/quicktime");

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".mp4", ".webm", ".ogg", ".mov");

    /** 视频最大 100MB */
    private static final long MAX_SIZE = 100 * 1024 * 1024L;

    private final TrainingExerciseMediaUtil media;

    public AdminUploadController(TrainingExerciseMediaUtil media) {
        this.media = media;
    }

    @Operation(summary = "上传动作教学视频", description = "仅管理员可操作。以表单文件上传视频，文件上限 100 MB。将返回的地址用于动作视频配置。")
    @PostMapping("/video")
    public Result<String> uploadVideo(MultipartFile file) {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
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
        return Result.success(media.upload(file, extension));
    }
}
