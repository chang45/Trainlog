package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.dto.TrainingExerciseDTO;
import org.examplexxx.trainlog.dto.TrainingExerciseVideoDTO;
import org.examplexxx.trainlog.vo.TrainingExerciseVO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.TrainingExerciseService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员：动作 / 视频库维护。
 */
@Tag(name = "管理员 · 动作库维护")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/admin/exercises")
public class AdminExerciseController {

    private final TrainingExerciseService exerciseService;

    public AdminExerciseController(TrainingExerciseService exerciseService) {
        this.exerciseService = exerciseService;
    }

    /** 动作列表（含视频地址） */
    @Operation(summary = "查询可管理的训练动作", description = "仅管理员可操作。列出动作库中的动作，供管理员选择和编辑。")
    @GetMapping
    public Result<List<TrainingExerciseVO>> list() {
        return Result.success(exerciseService.adminList());
    }

    /** 新增动作（可带视频） */
    @Operation(summary = "新增训练动作", description = "仅管理员可操作。录入动作名称、肌群、分类和教学资料。")
    @PostMapping
    public Result<TrainingExerciseVO> create(@RequestBody TrainingExerciseDTO dto) {
        return Result.success(ResponseMessageConstant.EXERCISE_ADDED, exerciseService.createExercise(dto));
    }

    /** 编辑动作（可改视频） */
    @Operation(summary = "修改训练动作", description = "仅管理员可操作。按动作编号更新动作描述、器械、难度和教学资料。")
    @PutMapping("/{id}")
    public Result<TrainingExerciseVO> update(
            @Parameter(description = "动作编号") @PathVariable Long id,
            @RequestBody TrainingExerciseDTO dto) {
        return Result.success(ResponseMessageConstant.EXERCISE_UPDATED, exerciseService.updateExercise(id, dto));
    }

    /** 删除动作 */
    @Operation(summary = "删除训练动作", description = "仅管理员可操作。按动作编号删除动作库条目，请先核对要删除的动作。")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "动作编号") @PathVariable Long id) {
        exerciseService.deleteExercise(id);
        return Result.success(ResponseMessageConstant.EXERCISE_DELETED, null);
    }

    /** 只更新视频地址（快捷操作） */
    @Operation(summary = "修改动作教学视频", description = "仅管理员可操作。将指定动作关联到已上传的教学视频地址。")
    @PutMapping("/{id}/video")
    public Result<TrainingExerciseVO> updateVideo(
            @Parameter(description = "动作编号") @PathVariable Long id,
            @RequestBody TrainingExerciseVideoDTO dto) {
        return Result.success(ResponseMessageConstant.VIDEO_SAVED,
                exerciseService.updateVideoUrl(id, dto == null ? null : dto.getVideoUrl()));
    }
}
