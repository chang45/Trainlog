package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/coach")
public class CoachController {
    private final CoachService service;
    public CoachController(CoachService service) { this.service = service; }

    @PostMapping("/invitations")
    public Result<CoachInvitation> invite(@RequestBody Map<String, String> body) {
        return Result.success(service.invite(body.get("username")));
    }
    @GetMapping("/invitations")
    public Result<List<CoachInvitation>> invitations() { return Result.success(service.invitations()); }
    @PostMapping("/invitations/{id}/accept")
    public Result<CoachRelation> accept(@PathVariable Long id) { return Result.success(service.accept(id)); }
    @PostMapping("/invitations/{id}/reject")
    public Result<Void> reject(@PathVariable Long id) { service.reject(id); return Result.success(null); }
    @GetMapping("/relation")
    public Result<CoachRelation> relation() { return Result.success(service.myRelation()); }
    @DeleteMapping("/relations/{id}")
    public Result<Void> end(@PathVariable Long id) { service.end(id); return Result.success(null); }
    @PutMapping("/relations/{id}/permissions")
    public Result<CoachRelation> permissions(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return Result.success(service.permissions(id, Boolean.TRUE.equals(body.get("dietAccess")),
                Boolean.TRUE.equals(body.get("bodyMetricsAccess"))));
    }
    @GetMapping("/students")
    public Result<List<CoachStudentVO>> students(@RequestParam(required = false) String filter) {
        return Result.success(service.students(filter));
    }
    @PostMapping("/students/{id}/programs")
    public Result<Long> createProgram(@PathVariable Long id, @RequestBody CoachProgramDTO body) {
        return Result.success(service.createProgram(id, body));
    }
    @PutMapping("/students/{id}/programs/{programId}")
    public Result<Void> updateProgram(@PathVariable Long id, @PathVariable Long programId,
                                      @RequestBody CoachProgramDTO body) {
        service.updateProgram(id, programId, body);
        return Result.success(null);
    }
    @GetMapping("/students/{id}/programs")
    public Result<List<org.examplexxx.trainlog.vo.TrainingProgramVO>> programs(@PathVariable Long id) {
        return Result.success(service.studentPrograms(id));
    }
    @GetMapping("/students/{id}/weeks/{weekStart}")
    public Result<List<WeeklyTaskVO>> studentWeek(@PathVariable Long id,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.success(service.studentWeek(id, weekStart));
    }
    @PostMapping("/students/{id}/weeks/{weekStart}/tasks")
    public Result<WeeklyTaskVO> addTask(@PathVariable Long id,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestBody CoachTaskDTO body) {
        return Result.success(service.addTask(id, weekStart, body));
    }
    @DeleteMapping("/students/{id}/tasks/{taskId}")
    public Result<Void> deleteTask(@PathVariable Long id, @PathVariable Long taskId) {
        service.deleteTask(id, taskId); return Result.success(null);
    }
    @GetMapping("/students/{id}/records")
    public Result<List<org.examplexxx.trainlog.vo.TrainingRecordVO>> records(@PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(service.studentRecords(id, from, to));
    }
}
