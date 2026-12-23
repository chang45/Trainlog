package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.dto.TrainingProgramDTO;
import org.examplexxx.trainlog.dto.TrainingProgramItemDTO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.TrainingProgramService;
import org.examplexxx.trainlog.vo.TrainingProgramItemVO;
import org.examplexxx.trainlog.vo.TrainingProgramVO;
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
 * 训练计划接口。每个用户只能操作自己的计划（userId 从 token 取）。
 */
@Tag(name = "个人训练计划")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/training/programs")
public class TrainingProgramController {

    private final TrainingProgramService trainingProgramService;

    public TrainingProgramController(TrainingProgramService trainingProgramService) {
        this.trainingProgramService = trainingProgramService;
    }

    /** 我的计划列表（含计划项） */
    @Operation(summary = "查询我的训练计划", description = "查看当前用户的计划列表及激活状态。")
    @GetMapping
    public Result<List<TrainingProgramVO>> list() {
        return Result.success(trainingProgramService.list());
    }

    /** 新建计划，可带初始计划项 */
    @Operation(summary = "创建训练计划", description = "填写计划名称、目标和训练项目，保存个人训练计划。")
    @PostMapping
    public Result<TrainingProgramVO> create(@RequestBody TrainingProgramDTO dto) {
        return Result.success(ResponseMessageConstant.PROGRAM_CREATED, trainingProgramService.create(dto));
    }

    /** 改计划名 / 描述 */
    @Operation(summary = "修改训练计划", description = "按计划编号提交新的计划信息，携带当前版本以检测并发修改。")
    @PutMapping("/{id}")
    public Result<TrainingProgramVO> update(
            @Parameter(description = "训练计划编号") @PathVariable Long id,
            @RequestBody TrainingProgramDTO dto) {
        return Result.success(ResponseMessageConstant.PROGRAM_UPDATED, trainingProgramService.update(id, dto));
    }

    /** 删除计划（计划项跟着级联删除） */
    @Operation(summary = "删除训练计划", description = "按编号移除当前用户的指定计划。")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "训练计划编号") @PathVariable Long id) {
        trainingProgramService.delete(id);
        return Result.success(ResponseMessageConstant.PROGRAM_DELETED, null);
    }

    /** 设为当前计划 */
    @Operation(summary = "激活训练计划", description = "将指定计划设为当前计划，同一时间只保留一个激活计划。")
    @PutMapping("/{id}/active")
    public Result<TrainingProgramVO> active(
            @Parameter(description = "训练计划编号") @PathVariable Long id) {
        return Result.success(ResponseMessageConstant.PROGRAM_ACTIVATED, trainingProgramService.setActive(id));
    }

    /** 加计划项 */
    @Operation(summary = "添加计划中的训练项目", description = "在指定计划内增加一个项目，填写分类、目标和排序信息。")
    @PostMapping("/{id}/items")
    public Result<TrainingProgramItemVO> addItem(
            @Parameter(description = "训练计划编号") @PathVariable Long id,
            @RequestBody TrainingProgramItemDTO dto) {
        return Result.success(ResponseMessageConstant.PROGRAM_ITEM_ADDED, trainingProgramService.addItem(id, dto));
    }

    /** 改计划项 */
    @Operation(summary = "修改计划中的训练项目", description = "按计划编号和项目编号修改目标、备注或顺序。")
    @PutMapping("/{id}/items/{itemId}")
    public Result<TrainingProgramItemVO> updateItem(
            @Parameter(description = "训练计划编号") @PathVariable Long id,
            @Parameter(description = "计划项编号") @PathVariable Long itemId,
            @RequestBody TrainingProgramItemDTO dto) {
        return Result.success(ResponseMessageConstant.PROGRAM_ITEM_UPDATED, trainingProgramService.updateItem(id, itemId, dto));
    }

    /** 删计划项 */
    @Operation(summary = "删除计划中的训练项目", description = "只移除指定的计划项，保留计划本身。")
    @DeleteMapping("/{id}/items/{itemId}")
    public Result<Void> deleteItem(
            @Parameter(description = "训练计划编号") @PathVariable Long id,
            @Parameter(description = "计划项编号") @PathVariable Long itemId) {
        trainingProgramService.deleteItem(id, itemId);
        return Result.success(ResponseMessageConstant.PROGRAM_ITEM_DELETED, null);
    }
}
