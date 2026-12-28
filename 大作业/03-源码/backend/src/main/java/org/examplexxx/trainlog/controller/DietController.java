package org.examplexxx.trainlog.controller;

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



    @GetMapping("/records")
    public Result<List<DietRecordVO>> list(@RequestParam(required = false) String date) {
        LocalDate day;
        try {
            day = StringUtils.hasText(date) ? LocalDate.parse(date) : LocalDate.now();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        }
        return Result.success(dietService.list(day));
    }

    @PostMapping("/records")
    public Result<DietRecordVO> create(@RequestBody DietRecordDTO dto) {
        return Result.success(ResponseMessageConstant.DIET_SAVED, dietService.create(dto));
    }

    @PutMapping("/records/{id}")
    public Result<DietRecordVO> update(@PathVariable Long id, @RequestBody DietRecordDTO dto) {
        return Result.success(ResponseMessageConstant.DIET_UPDATED, dietService.update(id, dto));
    }

    @DeleteMapping("/records/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        dietService.delete(id);
        return Result.success(null);
    }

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
    @PostMapping("/recognize/async")
    public Result<String> recognizeAsync(@RequestBody DietRecognitionDTO dto) {
        return Result.success(ResponseMessageConstant.RECOGNITION_SUBMITTED, recognitionProducer.submit(dto));
    }

    /**
     * 上传饮食图片到 OSS：按餐次和日期分目录
     * diet/{breakfast|lunch|dinner}/{yyyy-MM-dd}/{uuid}.{ext}
     */
    @PostMapping("/upload")
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file,
                                      @RequestParam("mealType") String mealType) {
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

    @GetMapping("/tasks/{taskId}")
    public Result<DietRecognitionTaskVO> task(@PathVariable String taskId) {
        return Result.success(taskService.get(taskId));
    }
}
