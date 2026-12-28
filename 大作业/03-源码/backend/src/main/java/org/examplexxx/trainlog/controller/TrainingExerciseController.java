package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.dto.TrainingExerciseVideoDTO;
import org.examplexxx.trainlog.vo.TrainingExerciseVO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.TrainingExerciseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 动作库接口：列表 + 详情。
 */
@RestController
@RequestMapping("/api/exercises")
public class TrainingExerciseController {

    private final TrainingExerciseService exerciseService;

    public TrainingExerciseController(TrainingExerciseService exerciseService) {
        this.exerciseService = exerciseService;
    }

    /**
     * 动作列表。
     *
     * <p>可选筛选：muscleGroup=CHEST、category=STRENGTH、keyword=卧推
     */
    @GetMapping
    public Result<List<TrainingExerciseVO>> list(
            @RequestParam(required = false) String muscleGroup,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword) {
        return Result.success(exerciseService.list(muscleGroup, category, keyword));
    }

    /** 动作详情 */
    @GetMapping("/{id}")
    public Result<TrainingExerciseVO> detail(@PathVariable Long id) {
        return Result.success(exerciseService.detail(id));
    }

    /**
     * 设置教学视频：PUT /api/exercises/{id}/video
     *
     * <p>body: { "videoUrl": "https://example.com/squat.mp4" }
     * 传空字符串表示清除视频。
     */
    @PutMapping("/{id}/video")
    public Result<TrainingExerciseVO> updateVideo(@PathVariable Long id,
                                                @RequestBody TrainingExerciseVideoDTO dto) {
        return Result.success(ResponseMessageConstant.VIDEO_SAVED,
                exerciseService.updateVideoUrl(id, dto == null ? null : dto.getVideoUrl()));
    }
}
