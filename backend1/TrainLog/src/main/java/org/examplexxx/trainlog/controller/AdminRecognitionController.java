package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.constant.MealTypeConstant;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.DietRecognitionDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mq.DietRecognitionProducer;
import org.examplexxx.trainlog.result.PageResult;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.examplexxx.trainlog.utils.AliOssUtil;
import org.examplexxx.trainlog.vo.RecognitionFailureVO;
import org.examplexxx.trainlog.vo.RecognitionQueueVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.UUID;

/**
 * 管理员：饮食识别死信管理 + 代上传。
 */
@Tag(name = "管理员 · 饮食识别任务")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/admin/recognition-failures")
public class AdminRecognitionController {

    private final DietRecognitionTaskService tasks;
    private final DietRecognitionProducer producer;
    private final AliOssUtil aliOssUtil;

    public AdminRecognitionController(DietRecognitionTaskService tasks,
                                      DietRecognitionProducer producer,
                                      AliOssUtil aliOssUtil) {
        this.tasks = tasks;
        this.producer = producer;
        this.aliOssUtil = aliOssUtil;
    }

    @Operation(summary = "分页查询识别失败的任务", description = "仅管理员可操作。查看失败任务及其重试信息，供管理员排查和重新提交。")
    @GetMapping
    public Result<PageResult<RecognitionFailureVO>> list(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page) {
        return Result.success(tasks.failures(page));
    }

    /** 任务积压监控：只读状态，不触发补发。 */
    @Operation(summary = "查询识别队列积压情况", description = "仅管理员可操作。只读取识别任务的积压状态，不会触发重新投递。")
    @GetMapping("/queue")
    public Result<RecognitionQueueVO> queue() {
        return Result.success(tasks.queueOverview());
    }

    @Operation(summary = "重新提交失败的识别任务", description = "仅管理员可操作。传入失败任务编号和列表中的当前手动重试次数，防止重复操作。")
    @PostMapping("/{taskId}/retry")
    public Result<Void> retry(
            @Parameter(description = "饮食识别任务编号") @PathVariable String taskId,
            @Parameter(description = "列表中显示的当前手动重试次数") @RequestParam int manualRetries) {
        tasks.replay(taskId, manualRetries);
        return Result.success(null);
    }

    /** 识别成功任务列表（管理端「处理成功」标签页） */
    @Operation(summary = "分页查询识别成功的任务", description = "仅管理员可操作。按页查看已成功处理的饮食识别任务。")
    @GetMapping("/successes")
    public Result<PageResult<RecognitionFailureVO>> successes(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page) {
        return Result.success(tasks.successes(page));
    }

    /**
     * 管理员代上传：选择用户 + 餐次 + 日期 + 图片，创建该用户的识别任务。
     * 图片按 diet/{早餐|午餐|晚餐}/日期/ 存放。
     */
    @Operation(summary = "代用户上传餐食并提交识别", description = "仅管理员可操作。指定用户、餐次和用餐日期，上传图片并为该用户创建识别任务。")
    @PostMapping("/upload")
    public Result<String> upload(
            @Parameter(description = "目标用户编号") @RequestParam Long userId,
            @Parameter(description = "餐次，如 BREAKFAST") @RequestParam String mealType,
            @Parameter(description = "用餐日期，格式 yyyy-MM-dd") @RequestParam(required = false) String eatenDate,
            @RequestParam("file") MultipartFile file) {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (userId == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "userId");
        }
        String meal = mealType == null ? "" : mealType.trim().toUpperCase(Locale.ROOT);
        if (!MealTypeConstant.ALL.contains(meal)) {
            throw new BizException(ErrorCode.MEAL_TYPE_INVALID);
        }
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.DIET_IMAGE_REQUIRED);
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new BizException(ErrorCode.IMAGE_TOO_LARGE);
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }
        LocalDate date;
        try {
            date = eatenDate == null || eatenDate.isBlank()
                    ? LocalDate.now() : LocalDate.parse(eatenDate);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        }

        String original = file.getOriginalFilename();
        String ext = original != null && original.contains(".")
                ? original.substring(original.lastIndexOf('.')).toLowerCase()
                : ".jpg";
        String objectName = "diet/" + meal.toLowerCase(Locale.ROOT) + "/" + date + "/"
                + UUID.randomUUID() + ext;
        try {
            String url = aliOssUtil.upload(file.getBytes(), objectName);
            DietRecognitionDTO dto = new DietRecognitionDTO();
            dto.setMealType(meal);
            dto.setImageUrl(url);
            dto.setEatenDate(date);
        return Result.success(ResponseMessageConstant.RECOGNITION_RETRIED, producer.submitFor(userId, dto));
        } catch (IOException e) {
            throw new BizException(ErrorCode.RECOGNITION_PUBLISH_FAILED);
        }
    }
}
