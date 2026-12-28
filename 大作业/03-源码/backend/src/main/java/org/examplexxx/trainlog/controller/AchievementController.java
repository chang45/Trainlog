package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/achievements")
public class AchievementController {

    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @GetMapping
    public Result<List<AchievementVO>> list() {
        return Result.success(achievementService.list());
    }
}
