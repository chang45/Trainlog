package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/training")
public class TrainingRecordController {

    public TrainingRecordController(TrainingRecordService trainingRecordService, CoachService coachService) {
        this.trainingRecordService = trainingRecordService;
        this.coachService = coachService;
    }


    private final TrainingRecordService trainingRecordService;
    private final CoachService coachService;

    @GetMapping("/weeks/{weekStart}/tasks")
    public Result<List<org.examplexxx.trainlog.vo.WeeklyTaskVO>> weekTasks(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.success(coachService.myWeek(weekStart));
    }
    @GetMapping("/years/{year}/tasks")
    public Result<List<org.examplexxx.trainlog.vo.WeeklyTaskVO>> yearTasks(@PathVariable int year) {
        return Result.success(coachService.myYear(year));
    }


    /** 新增训练记录 */
    @PostMapping("/records")
    public Result<TrainingRecordVO> create(@RequestBody TrainingRecordDTO dto) {
        return Result.success(ResponseMessageConstant.RECORD_SAVED, trainingRecordService.create(dto));
    }

    /** 分页查询（page/size/keyword/type/from/to） */
    @GetMapping("/records")
    public Result<PageResult<TrainingRecordVO>> page(TrainingRecordQueryDTO query) {
        return Result.success(trainingRecordService.page(query));
    }

    /** 修改训练记录 */
    @PutMapping("/records/{id}")
    public Result<TrainingRecordVO> update(@PathVariable Long id,
                                           @RequestBody TrainingRecordDTO dto) {
        return Result.success(ResponseMessageConstant.RECORD_UPDATED, trainingRecordService.update(id, dto));
    }

    /** 删除训练记录 */
    @DeleteMapping("/records/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        trainingRecordService.delete(id);
        return Result.success(ResponseMessageConstant.RECORD_DELETED, null);
    }

    /** 统计：概览 / 统计页用，days 默认 7 天 */
    @GetMapping("/stats")
    public Result<TrainingStatsVO> stats(@RequestParam(defaultValue = "7") int days) {
        return Result.success(trainingRecordService.stats(days));
    }

    /**
     * 导出训练记录为 CSV：GET /api/training/export?from=2025-01-01&to=2025-12-31
     *
     * <p>from / to 都可不传，不传表示全部。
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] data = trainingRecordService.exportCsv(from, to);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"training-" + LocalDate.now() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(data);
    }
}
