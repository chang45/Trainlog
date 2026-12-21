package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.CaloriesDTO;
import org.examplexxx.trainlog.dto.DailyCaloriesDTO;
import org.examplexxx.trainlog.dto.ProteinDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.CaloriesService;
import org.examplexxx.trainlog.service.DailyCaloriesService;
import org.examplexxx.trainlog.service.ProteinService;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import org.examplexxx.trainlog.vo.CaloriesVO;
import org.examplexxx.trainlog.vo.DailyCaloriesVO;
import org.examplexxx.trainlog.vo.ProteinVO;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * AI 相关接口。
 *
 * <p>所有接口都会调用大模型，统一做「每用户每分钟 10 次」限流，防止额度被刷。
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    /** 每用户每分钟最多 10 次 AI 请求 */
    private static final int AI_RATE_LIMIT_PER_MINUTE = 10;

    private final CaloriesService caloriesService;
    private final DailyCaloriesService dailyCaloriesService;
    private final ProteinService proteinService;
    private final RedisRateLimiterUtil redisRateLimiterUtil;

    public AiController(CaloriesService caloriesService,
                        DailyCaloriesService dailyCaloriesService,
                        ProteinService proteinService,
                        RedisRateLimiterUtil redisRateLimiterUtil) {
        this.caloriesService = caloriesService;
        this.dailyCaloriesService = dailyCaloriesService;
        this.proteinService = proteinService;
        this.redisRateLimiterUtil = redisRateLimiterUtil;
    }

    /**
     * 估算一次训练消耗的热量（火山引擎方舟大模型）。
     */
    @PostMapping("/calories")
    public Result<CaloriesVO> estimateCalories(@RequestBody CaloriesDTO request) {
        checkAiRateLimit();
        return Result.success(caloriesService.estimate(request));
    }

    /**
     * 根据身高体重推算每天的基础代谢和总消耗。
     */
    @PostMapping("/daily-calories")
    public Result<DailyCaloriesVO> estimateDailyCalories(
            @RequestBody(required = false) DailyCaloriesDTO request) {
        checkAiRateLimit();
        return Result.success(dailyCaloriesService.estimate(request));
    }

    /**
     * 推算每天正常维持和增肌所需的蛋白质。
     */
    @PostMapping("/protein")
    public Result<ProteinVO> estimateProtein(
            @RequestBody(required = false) ProteinDTO request) {
        checkAiRateLimit();
        return Result.success(proteinService.estimate(request));
    }

    private void checkAiRateLimit() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        boolean allowed = redisRateLimiterUtil.allow(
                RedisKeyConstant.AI_RATE_LIMIT + userId,
                AI_RATE_LIMIT_PER_MINUTE,
                Duration.ofMinutes(1));
        if (!allowed) {
            throw new BizException(ErrorCode.AI_RATE_LIMITED);
        }
    }
}
