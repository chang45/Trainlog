package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.constant.RecognitionConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import java.time.Duration;
import org.examplexxx.trainlog.enums.ErrorCode;

import org.examplexxx.trainlog.dto.DietRecordDTO;
import org.examplexxx.trainlog.dto.DietRecognitionDTO;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mq.DietRecognitionProducer;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.DietRecognitionService;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.examplexxx.trainlog.service.DietService;
import org.examplexxx.trainlog.utils.AliOssUtil;
import org.examplexxx.trainlog.vo.DietRecordVO;
import org.examplexxx.trainlog.vo.DietRecognitionTaskVO;
import org.examplexxx.trainlog.vo.DietRecognitionVO;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

/**
 * 每日饮食：记录 + 图片识别。
 */
@Tag(name = "饮食记录与图片识别")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/diet")
public class DietController {

    public DietController(DietService dietService, DietRecognitionService recognitionService, DietRecognitionProducer recognitionProducer, DietRecognitionTaskService taskService, AliOssUtil aliOssUtil, RedisRateLimiterUtil rateLimiter) {
        this.dietService = dietService;
        this.recognitionService = recognitionService;
        this.recognitionProducer = recognitionProducer;
        this.taskService = taskService;
        this.aliOssUtil = aliOssUtil;
        this.rateLimiter = rateLimiter;
    }


    private final DietService dietService;
    private final DietRecognitionService recognitionService;
    private final DietRecognitionProducer recognitionProducer;
    private final DietRecognitionTaskService taskService;
    private final AliOssUtil aliOssUtil;
    private final RedisRateLimiterUtil rateLimiter;



    @Operation(summary = "查询某日饮食记录", description = "按用餐日期查看当前用户的饮食记录，未指定日期时查询今天。")
    @GetMapping("/records")
    public Result<List<DietRecordVO>> list(
            @Parameter(description = "用餐日期，格式 yyyy-MM-dd") @RequestParam(required = false) String date) {
        LocalDate day;
        try {
            day = StringUtils.hasText(date) ? LocalDate.parse(date) : LocalDate.now();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        }
        return Result.success(dietService.list(day));
    }

    @Operation(summary = "新增饮食记录", description = "记录用餐日期、餐次、食物名称、热量和营养成分。")
    @PostMapping("/records")
    public Result<DietRecordVO> create(@RequestBody DietRecordDTO dto) {
        return Result.success(ResponseMessageConstant.DIET_SAVED, dietService.create(dto));
    }

    @Operation(summary = "修改饮食记录", description = "按记录编号更正食物、用餐时间及营养数据。")
    @PutMapping("/records/{id}")
    public Result<DietRecordVO> update(
            @Parameter(description = "饮食记录编号") @PathVariable Long id,
            @RequestBody DietRecordDTO dto) {
        return Result.success(ResponseMessageConstant.DIET_UPDATED, dietService.update(id, dto));
    }

    @Operation(summary = "删除饮食记录", description = "按记录编号删除当前用户的一条饮食记录。")
    @DeleteMapping("/records/{id}")
    public Result<Void> delete(
            @Parameter(description = "饮食记录编号") @PathVariable Long id) {
        dietService.delete(id);
        return Result.success(null);
    }

    @Operation(summary = "同步识别餐食图片", description = "提交图片地址或 Base64 图片，等待并返回食物名称、热量和营养素估算。")
    @PostMapping("/recognize")
    public Result<DietRecognitionVO> recognize(@RequestBody DietRecognitionDTO dto) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        if (!rateLimiter.allow(RedisKeyConstant.RECOGNITION_RATE_LIMIT + userId,
                RecognitionConstant.MAX_SUBMISSIONS_PER_MINUTE, Duration.ofMinutes(1)))
            throw new BizException(ErrorCode.AI_RATE_LIMITED);
        return Result.success(recognitionService.recognize(dto));
    }

    /**
     * 异步识别：先返回 taskId，前端轮询 /api/diet/tasks/{taskId}。
     */
    @Operation(summary = "提交异步餐食识别任务", description = "提交后返回任务编号，用该编号查询处理进度。重复提交同一请求时沿用 requestId。")
    @PostMapping("/recognize/async")
    public Result<String> recognizeAsync(@RequestBody DietRecognitionDTO dto) {
        return Result.success(ResponseMessageConstant.RECOGNITION_SUBMITTED, recognitionProducer.submit(dto));
    }

    /**
     * 上传饮食图片到 OSS：按餐次和日期分目录
     * diet/{breakfast|lunch|dinner}/{yyyy-MM-dd}/{uuid}.{ext}
     */
    @Operation(summary = "上传待识别的餐食图片", description = "按餐次上传图片至 OSS，获得图片地址后再调用识别接口。单张不超过 5 MB。")
    @PostMapping("/upload")
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file,
                                      @Parameter(description = "餐次，如 BREAKFAST") @RequestParam("mealType") String mealType) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.DIET_IMAGE_REQUIRED);
        }
        String meal = mealType == null ? "" : mealType.trim().toLowerCase();
        if (!meal.equals("breakfast") && !meal.equals("lunch") && !meal.equals("dinner")) {
            throw new BizException(ErrorCode.PARAM_MISSING, "mealType");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new BizException(ErrorCode.IMAGE_TOO_LARGE);
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }
        String original = file.getOriginalFilename();
        String ext = original != null && original.contains(".")
                ? original.substring(original.lastIndexOf('.')).toLowerCase()
                : ".jpg";
        String objectName = "diet/" + meal + "/" + LocalDate.now() + "/" + UUID.randomUUID() + ext;
        try {
        return Result.success(ResponseMessageConstant.IMAGE_UPLOADED, aliOssUtil.upload(file.getBytes(), objectName));
        } catch (IOException e) {
            throw new BizException(ErrorCode.RECOGNITION_SUBMIT_FAILED);
        }
    }

    @Operation(summary = "查询餐食识别进度和结果", description = "按任务编号查看识别状态，判断是否完成或失败。")
    @GetMapping("/tasks/{taskId}")
    public Result<DietRecognitionTaskVO> task(
            @Parameter(description = "饮食识别任务编号") @PathVariable String taskId) {
        return Result.success(taskService.get(taskId));
    }
}
