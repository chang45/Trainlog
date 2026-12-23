package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "运动与营养估算")
@SecurityRequirement(name = "loginToken")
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
    @Operation(summary = "估算单次训练消耗", description = "按训练项目、时长、强度及有氧或力量训练数据估算消耗的千卡数。")
    @PostMapping("/calories")
    public Result<CaloriesVO> estimateCalories(@RequestBody CaloriesDTO request) {
        checkAiRateLimit();
        return Result.success(caloriesService.estimate(request));
    }

    /**
     * 根据身高体重推算每天的基础代谢和总消耗。
     */
    @Operation(summary = "估算每日热量需求", description = "根据身高、体重、年龄和性别估算基础代谢与每日总消耗。")
    @PostMapping("/daily-calories")
    public Result<DailyCaloriesVO> estimateDailyCalories(
            @RequestBody(required = false) DailyCaloriesDTO request) {
        checkAiRateLimit();
        return Result.success(dailyCaloriesService.estimate(request));
    }

    /**
     * 推算每天正常维持和增肌所需的蛋白质。
     */
    @Operation(summary = "估算每日蛋白质摄入量", description = "按身体数据估算维持、增肌和减脂等目标下每日所需的蛋白质克数。")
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
