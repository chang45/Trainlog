package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.dto.WorkoutSessionDTO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.WorkoutService;
import org.examplexxx.trainlog.vo.WorkoutSessionVO;
import org.examplexxx.trainlog.vo.WorkoutInsightsVO.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "训练会话、个人纪录与通知")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/workouts")
public class WorkoutController {
    private final WorkoutService workouts;
    public WorkoutController(WorkoutService workouts) { this.workouts = workouts; }

    @Operation(summary = "保存完整训练会话", description = "同一个客户端会话编号重试时不会重复写入，所有动作与周任务匹配在同一事务中完成。")
    @PostMapping("/sessions")
    public Result<WorkoutSessionVO> save(@RequestBody WorkoutSessionDTO dto) { return Result.success(workouts.save(dto)); }
    @Operation(summary = "最近训练会话")
    @GetMapping("/sessions")
    public Result<List<WorkoutSessionVO>> sessions() { return Result.success(workouts.sessions()); }
    @Operation(summary = "查看会话动作与逐组明细")
    @GetMapping("/sessions/{id}")
    public Result<WorkoutSessionVO> session(@PathVariable Long id) { return Result.success(workouts.session(id)); }
    @Operation(summary = "查看个人最大重量和训练容量")
    @GetMapping("/personal-records")
    public Result<List<PersonalRecord>> personalRecords() { return Result.success(workouts.personalRecords()); }

    @Operation(summary = "按动作查询每日负重、次数和训练容量趋势")
    @GetMapping("/exercise-trend")
    public Result<List<ExerciseTrendPoint>> exerciseTrend(@RequestParam(required=false) Long exerciseId,
        @RequestParam(required=false) String title,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(workouts.exerciseTrend(exerciseId,title,from,to));
    }
    @Operation(summary = "训练日历")
    @GetMapping("/calendar")
    public Result<List<CalendarDay>> calendar(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(workouts.calendar(from,to));
    }
    @Operation(summary = "生成 AI 周报的真实数据摘要")
    @GetMapping("/weekly-summary")
    public Result<String> weeklySummary() { return Result.success(workouts.weeklySummary()); }
    @Operation(summary = "同步教练计划、成就和训练提醒")
    @PostMapping("/notifications/sync")
    public Result<List<Notification>> sync() { return Result.success(workouts.syncNotifications()); }
    @Operation(summary = "查询最近消息通知")
    @GetMapping("/notifications")
    public Result<List<Notification>> notifications() { return Result.success(workouts.notifications()); }
    @Operation(summary = "查询通知未读数")
    @GetMapping("/notifications/unread")
    public Result<Integer> unread() { return Result.success(workouts.unreadCount()); }
    @Operation(summary = "标记指定通知或全部通知已读")
    @PostMapping("/notifications/read")
    public Result<Void> read(@RequestParam(required=false) Long id) {
        workouts.markRead(id);
        return Result.success(null);
    }
}
