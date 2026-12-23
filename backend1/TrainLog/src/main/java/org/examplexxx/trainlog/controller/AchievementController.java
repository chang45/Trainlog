package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.AchievementService;
import org.examplexxx.trainlog.vo.AchievementVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 成就徽章接口。
 */
@Tag(name = "成就与徽章")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/achievements")
public class AchievementController {

    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @Operation(summary = "查询我的成就", description = "查看各项成就的达成条件、完成进度和解锁状态。")
    @GetMapping
    public Result<List<AchievementVO>> list() {
        return Result.success(achievementService.list());
    }
}
