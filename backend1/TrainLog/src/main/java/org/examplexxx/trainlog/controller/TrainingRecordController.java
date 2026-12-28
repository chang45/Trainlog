package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.dto.TrainingRecordQueryDTO;
import org.examplexxx.trainlog.result.PageResult;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.TrainingRecordService;
import org.examplexxx.trainlog.service.CoachService;
import java.util.List;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import org.examplexxx.trainlog.vo.TrainingStatsVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 训练记录接口。当前登录用户由 JwtTokenAdminInterceptor 解析 admin-token 后写入 BaseContext。
 */
@Tag(name = "训练记录与统计")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/training")
public class TrainingRecordController {

    public TrainingRecordController(TrainingRecordService trainingRecordService, CoachService coachService) {
        this.trainingRecordService = trainingRecordService;
        this.coachService = coachService;
    }


    private final TrainingRecordService trainingRecordService;
    private final CoachService coachService;

    @Operation(summary = "查询我的周训练任务", description = "按周起始日期查看任务列表和完成状态。")
    @GetMapping("/weeks/{weekStart}/tasks")
    public Result<List<org.examplexxx.trainlog.vo.WeeklyTaskVO>> weekTasks(
            @Parameter(description = "周起始日期，格式 yyyy-MM-dd") @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.success(coachService.myWeek(weekStart));
    }
    @Operation(summary = "查询我的年度训练任务", description = "按年份汇总个人训练任务和完成情况。")
    @GetMapping("/years/{year}/tasks")
    public Result<List<org.examplexxx.trainlog.vo.WeeklyTaskVO>> yearTasks(
            @Parameter(description = "四位年份，如 2026") @PathVariable int year) {
        return Result.success(coachService.myYear(year));
    }


    /** 新增训练记录 */
    @Operation(summary = "新增训练记录", description = "每个动作可独立记录，未指定 taskId 时自动匹配周任务。同一用户同一天同一训练类型最多完成一项周任务。")
    @PostMapping("/records")
    public Result<TrainingRecordVO> create(@RequestBody TrainingRecordDTO dto) {
        return Result.success(ResponseMessageConstant.RECORD_SAVED, trainingRecordService.create(dto));
    }

    /** 分页查询（page/size/keyword/type/from/to） */
    @Operation(summary = "分页查询训练记录", description = "按日期区间、项目和关键词筛选，支持分页查询。")
    @GetMapping("/records")
    public Result<PageResult<TrainingRecordVO>> page(@ParameterObject TrainingRecordQueryDTO query) {
        return Result.success(trainingRecordService.page(query));
    }

    /** 修改训练记录 */
    @Operation(summary = "修改训练记录", description = "按记录编号修改训练项目、日期、时长及运动数据。")
    @PutMapping("/records/{id}")
    public Result<TrainingRecordVO> update(
            @Parameter(description = "训练记录编号") @PathVariable Long id,
            @RequestBody TrainingRecordDTO dto) {
        return Result.success(ResponseMessageConstant.RECORD_UPDATED, trainingRecordService.update(id, dto));
    }

    /** 删除训练记录 */
    @Operation(summary = "删除训练记录", description = "按记录编号移除本人保存的一次训练。")
    @DeleteMapping("/records/{id}")
    public Result<Void> delete(
            @Parameter(description = "训练记录编号") @PathVariable Long id) {
        trainingRecordService.delete(id);
        return Result.success(ResponseMessageConstant.RECORD_DELETED, null);
    }

    /** 统计：概览 / 统计页用，days 默认 7 天 */
    @Operation(summary = "查看近期训练统计", description = "汇总指定天数内的训练数据，默认统计最近 7 天。")
    @GetMapping("/stats")
    public Result<TrainingStatsVO> stats(
            @Parameter(description = "统计最近多少天") @RequestParam(defaultValue = "7") int days) {
        return Result.success(trainingRecordService.stats(days));
    }

    /**
     * 导出训练记录为 CSV：GET /api/training/export?from=2025-01-01&to=2025-12-31
     *
     * <p>from / to 都可不传，不传表示全部。
     */
    @Operation(summary = "导出训练记录 CSV", description = "按日期范围下载训练记录，不传起止日期时导出全部记录。")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @Parameter(description = "开始日期，格式 yyyy-MM-dd") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "结束日期，格式 yyyy-MM-dd") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] data = trainingRecordService.exportCsv(from, to);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"training-" + LocalDate.now() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(data);
    }
}
