package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.dto.CoachProgramDTO;
import org.examplexxx.trainlog.dto.CoachTaskDTO;
import org.examplexxx.trainlog.entity.CoachInvitation;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.CoachService;
import org.examplexxx.trainlog.vo.CoachStudentVO;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 教练与学员协作接口，权限统一在 Service 中检查。 */
@Tag(name = "教练与学员协作")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/coach")
public class CoachController {
    private final CoachService service;
    public CoachController(CoachService service) { this.service = service; }

    @Operation(summary = "发送学员绑定邀请", description = "教练在请求体的 username 字段填写学员用户名，学员接受后建立绑定关系。")
    @PostMapping("/invitations")
    public Result<CoachInvitation> invite(@RequestBody Map<String, String> body) {
        return Result.success(service.invite(body.get("username")));
    }
    @Operation(summary = "查看教练邀请", description = "查看与当前账号相关的教练绑定邀请及其处理状态。")
    @GetMapping("/invitations")
    public Result<List<CoachInvitation>> invitations() { return Result.success(service.invitations()); }
    @Operation(summary = "接受教练邀请", description = "受邀学员确认邀请并与教练建立绑定关系。")
    @PostMapping("/invitations/{id}/accept")
    public Result<CoachRelation> accept(
            @Parameter(description = "邀请编号") @PathVariable Long id) { return Result.success(service.accept(id)); }
    @Operation(summary = "拒绝教练邀请", description = "受邀学员拒绝指定邀请，不建立绑定关系。")
    @PostMapping("/invitations/{id}/reject")
    public Result<Void> reject(
            @Parameter(description = "邀请编号") @PathVariable Long id) { service.reject(id); return Result.success(null); }
    @Operation(summary = "查询我的教练关系", description = "学员查看当前绑定的教练和授权信息。")
    @GetMapping("/relation")
    public Result<CoachRelation> relation() { return Result.success(service.myRelation()); }
    @Operation(summary = "解除教练与学员的绑定", description = "按关系编号解除绑定，原教练随即失去相应的学员访问权限。")
    @DeleteMapping("/relations/{id}")
    public Result<Void> end(
            @Parameter(description = "绑定关系编号") @PathVariable Long id) { service.end(id); return Result.success(null); }
    @Operation(summary = "修改教练的数据查看权限", description = "学员通过 dietAccess 和 bodyMetricsAccess 分别控制饮食和身体指标的访问权限。")
    @PutMapping("/relations/{id}/permissions")
    public Result<CoachRelation> permissions(
            @Parameter(description = "绑定关系编号") @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        return Result.success(service.permissions(id, Boolean.TRUE.equals(body.get("dietAccess")),
                Boolean.TRUE.equals(body.get("bodyMetricsAccess"))));
    }
    @Operation(summary = "查询我负责的学员", description = "教练查看已绑定学员，可筛选尚未安排计划或近期未训练的学员。")
    @GetMapping("/students")
    public Result<List<CoachStudentVO>> students(
            @Parameter(description = "不传表示全部，UNPLANNED 表示未安排计划，INACTIVE 表示近期未训练") @RequestParam(required = false) String filter) {
        return Result.success(service.students(filter));
    }
    @Operation(summary = "为学员创建训练计划", description = "教练为已绑定学员安排训练目标和任务，未指定周时使用本周。")
    @PostMapping("/students/{id}/programs")
    public Result<Long> createProgram(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @RequestBody CoachProgramDTO body) {
        return Result.success(service.createProgram(id, body));
    }
    @Operation(summary = "修改学员训练计划", description = "按学员编号和计划编号修改计划，保留已完成的任务及历史记录。")
    @PutMapping("/students/{id}/programs/{programId}")
    public Result<Void> updateProgram(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @Parameter(description = "训练计划编号") @PathVariable Long programId,
            @RequestBody CoachProgramDTO body) {
        service.updateProgram(id, programId, body);
        return Result.success(null);
    }
    @Operation(summary = "查询学员的训练计划", description = "教练查看已绑定学员的计划，区分学员自建和教练安排的计划。")
    @GetMapping("/students/{id}/programs")
    public Result<List<org.examplexxx.trainlog.vo.TrainingProgramVO>> programs(
            @Parameter(description = "学员编号") @PathVariable Long id) {
        return Result.success(service.studentPrograms(id));
    }
    @Operation(summary = "查询学员某周的训练任务", description = "教练按学员编号和周起始日期查看任务安排及完成情况。")
    @GetMapping("/students/{id}/weeks/{weekStart}")
    public Result<List<WeeklyTaskVO>> studentWeek(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @Parameter(description = "周起始日期，格式 yyyy-MM-dd") @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.success(service.studentWeek(id, weekStart));
    }
    @Operation(summary = "为学员添加周训练任务", description = "教练在指定周新增训练项目，可填写目标时长、距离和备注。")
    @PostMapping("/students/{id}/weeks/{weekStart}/tasks")
    public Result<WeeklyTaskVO> addTask(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @Parameter(description = "周起始日期，格式 yyyy-MM-dd") @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestBody CoachTaskDTO body) {
        return Result.success(service.addTask(id, weekStart, body));
    }
    @Operation(summary = "删除学员的周训练任务", description = "教练按学员编号和任务编号删除有权管理的未完成任务。")
    @DeleteMapping("/students/{id}/tasks/{taskId}")
    public Result<Void> deleteTask(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @Parameter(description = "周训练任务编号") @PathVariable Long taskId) {
        service.deleteTask(id, taskId); return Result.success(null);
    }
    @Operation(summary = "查询学员的训练记录", description = "教练按起止日期查看已绑定学员的实际训练情况。")
    @GetMapping("/students/{id}/records")
    public Result<List<org.examplexxx.trainlog.vo.TrainingRecordVO>> records(
            @Parameter(description = "学员编号") @PathVariable Long id,
            @Parameter(description = "开始日期，格式 yyyy-MM-dd") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "结束日期，格式 yyyy-MM-dd") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(service.studentRecords(id, from, to));
    }
}
