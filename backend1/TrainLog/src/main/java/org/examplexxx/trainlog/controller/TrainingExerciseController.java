package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "训练动作库")
@SecurityRequirement(name = "loginToken")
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
    @Operation(summary = "浏览和筛选训练动作", description = "可按目标肌群、训练分类和动作关键词组合筛选。")
    @GetMapping
    public Result<List<TrainingExerciseVO>> list(
            @Parameter(description = "目标肌群，如 CHEST") @RequestParam(required = false) String muscleGroup,
            @Parameter(description = "训练分类，如 STRENGTH") @RequestParam(required = false) String category,
            @Parameter(description = "搜索关键词") @RequestParam(required = false) String keyword) {
        return Result.success(exerciseService.list(muscleGroup, category, keyword));
    }

    /** 动作详情 */
    @Operation(summary = "查看训练动作详情", description = "按动作编号查看器械、动作要领和教学视频等信息。")
    @GetMapping("/{id}")
    public Result<TrainingExerciseVO> detail(
            @Parameter(description = "动作编号") @PathVariable Long id) {
        return Result.success(exerciseService.detail(id));
    }

    /**
     * 设置教学视频：PUT /api/exercises/{id}/video
     *
     * <p>body: { "videoUrl": "https://example.com/squat.mp4" }
     * 传空字符串表示清除视频。
     */
    @Operation(summary = "设置或清除动作教学视频", description = "传入 videoUrl 设置视频地址，传空字符串清除原视频。")
    @PutMapping("/{id}/video")
    public Result<TrainingExerciseVO> updateVideo(
            @Parameter(description = "动作编号") @PathVariable Long id,
            @RequestBody TrainingExerciseVideoDTO dto) {
        return Result.success(ResponseMessageConstant.VIDEO_SAVED,
                exerciseService.updateVideoUrl(id, dto == null ? null : dto.getVideoUrl()));
    }
}
