package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/admin/exercises")
public class AdminExerciseController {

    private final TrainingExerciseService exerciseService;

    public AdminExerciseController(TrainingExerciseService exerciseService) {
        this.exerciseService = exerciseService;
    }

    /** 动作列表（含视频地址） */
    @GetMapping
    public Result<List<TrainingExerciseVO>> list() {
        return Result.success(exerciseService.adminList());
    }

    /** 新增动作（可带视频） */
    @PostMapping
    public Result<TrainingExerciseVO> create(@RequestBody TrainingExerciseDTO dto) {
        return Result.success(ResponseMessageConstant.EXERCISE_ADDED, exerciseService.createExercise(dto));
    }

    /** 编辑动作（可改视频） */
    @PutMapping("/{id}")
    public Result<TrainingExerciseVO> update(@PathVariable Long id,
                                           @RequestBody TrainingExerciseDTO dto) {
        return Result.success(ResponseMessageConstant.EXERCISE_UPDATED, exerciseService.updateExercise(id, dto));
    }

    /** 删除动作 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        exerciseService.deleteExercise(id);
        return Result.success(ResponseMessageConstant.EXERCISE_DELETED, null);
    }

    /** 只更新视频地址（快捷操作） */
    @PutMapping("/{id}/video")
    public Result<TrainingExerciseVO> updateVideo(@PathVariable Long id,
                                                @RequestBody TrainingExerciseVideoDTO dto) {
        return Result.success(ResponseMessageConstant.VIDEO_SAVED,
                exerciseService.updateVideoUrl(id, dto == null ? null : dto.getVideoUrl()));
    }
}
