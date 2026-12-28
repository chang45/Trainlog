package org.examplexxx.trainlog;

import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.service.CoachService;
import org.examplexxx.trainlog.service.TrainingRecordService;
import org.examplexxx.trainlog.service.TrainingProgramService;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.CoachTaskDTO;
import org.examplexxx.trainlog.dto.CoachProgramDTO;
import org.examplexxx.trainlog.dto.TrainingProgramDTO;
import org.examplexxx.trainlog.dto.TrainingProgramItemDTO;
import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.CoachInvitation;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.exception.BizException;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestConstructor;
import org.springframework.boot.test.context.SpringBootTest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 在本地 MySQL 上验证教练工作台、周任务与邀请的 XML 查询。 */
@SpringBootTest
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class CoachMapperIntegrationTests {
    private final CoachMapper mapper;
    private final AuthMapper users;
    private final CoachService coachService;
    private final TrainingRecordService recordService;
    private final TrainingProgramService programService;

    CoachMapperIntegrationTests(CoachMapper mapper, AuthMapper users, CoachService coachService,
                                TrainingRecordService recordService, TrainingProgramService programService) {
        this.mapper = mapper;
        this.users = users;
        this.coachService = coachService;
        this.recordService = recordService;
        this.programService = programService;
    }

    @Test
    void queriesEmptyCoachAndStudentSafely() {
        LocalDate monday = LocalDate.of(2026, 12, 14);
        assertTrue(mapper.students(-1L, monday).isEmpty());
        assertTrue(mapper.weekTasks(-1L, monday).isEmpty());
        assertTrue(mapper.invitationsForStudent(-1L).isEmpty());
        assertTrue(mapper.rangeTasks(-1L, monday, monday.plusDays(6)).isEmpty());
    }

    @Test
    @Transactional
    void invitationWorkoutReviewAndRevocation() {
        SysUser coach = temporaryUser();
        SysUser student = temporaryUser();
        users.updateRole(coach.getId(), "COACH");
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        try {
            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            CoachInvitation invitation = coachService.invite(student.getUsername());
            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            CoachRelation relation = coachService.accept(invitation.getId());

            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            CoachTaskDTO task = new CoachTaskDTO();
            task.setCategory("CARDIO");
            task.setType("INCLINE");
            task.setScheduledDate(LocalDate.now());
            Long taskId = coachService.addTask(student.getId(), monday, task).getId();

            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            TrainingRecordDTO record = new TrainingRecordDTO();
            record.setTitle("爬坡训练");
            record.setCategory("CARDIO");
            record.setType("INCLINE");
            record.setTrainingDate(LocalDate.now());
            record.setDurationMinutes(30);
            var savedRecord = recordService.create(record);
            Long recordId = savedRecord.getId();
            assertEquals(taskId, savedRecord.getTaskId());
            assertEquals(taskId, recordService.update(recordId, record).getTaskId());
            assertEquals(recordId, coachService.myWeek(monday).stream()
                    .filter(item -> item.getId().equals(taskId)).findFirst().orElseThrow().getRecordId());

            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            assertEquals(1, coachService.studentRecords(student.getId(), monday, monday.plusDays(6)).size());

            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            coachService.end(relation.getId());
            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            assertThrows(BizException.class, () -> coachService.studentWeek(student.getId(), monday));
        } finally {
            BaseContext.clear();
        }
    }

    private SysUser temporaryUser() {
        SysUser user = new SysUser();
        user.setUsername("coach-test-" + UUID.randomUUID().toString().substring(0, 12));
        user.setPasswordHash("test-only-disabled-login");
        user.setEnabled(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setLoginCount(0);
        users.insert(user);
        return user;
    }

    @Test
    @Transactional
    void multipleExercisesOnSameDayShareOneWeeklyCredit() {
        SysUser student = temporaryUser();
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        try {
            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            TrainingProgramDTO program = new TrainingProgramDTO();
            program.setName("训练计划小组计数");
            program.setGoal("MAINTAIN");
            TrainingProgramItemDTO chest1 = new TrainingProgramItemDTO();
            chest1.setCategory("STRENGTH"); chest1.setType("CHEST");
            TrainingProgramItemDTO chest2 = new TrainingProgramItemDTO();
            chest2.setCategory("STRENGTH"); chest2.setType("CHEST");
            TrainingProgramItemDTO back = new TrainingProgramItemDTO();
            back.setCategory("STRENGTH"); back.setType("BACK");
            program.setItems(List.of(chest1, chest2, back));
            programService.create(program);
            coachService.myWeek(monday);

            TrainingRecordDTO record = new TrainingRecordDTO();
            record.setCategory("STRENGTH"); record.setType("CHEST");
            record.setTitle("卧推"); record.setTrainingDate(monday);
            record.setDurationMinutes(20); record.setSets(4); record.setReps(8);
            var press = recordService.create(record);
            assertTrue(press.getTaskId() != null);
            record.setTitle("飞鸟");
            var fly = recordService.create(record);
            assertEquals(null, fly.getTaskId());
            assertEquals(1L, coachService.myWeek(monday).stream().filter(row -> "DONE".equals(row.getStatus())).count());
            assertEquals(2, recordService.stats(7).getSessions());

            record.setType("BACK"); record.setTitle("划船");
            var row = recordService.create(record);
            assertTrue(row.getTaskId() != null);
            assertEquals(2L, coachService.myWeek(monday).stream().filter(task -> "DONE".equals(task.getStatus())).count());

            record.setType("CHEST"); record.setTitle("上斜卧推"); record.setTrainingDate(monday.plusDays(1));
            var nextDay = recordService.create(record);
            assertTrue(nextDay.getTaskId() != null);
            assertEquals(3L, coachService.myWeek(monday).stream().filter(task -> "DONE".equals(task.getStatus())).count());

            recordService.delete(press.getId());
            assertEquals(fly.getId(), mapper.taskById(press.getTaskId()).getRecordId());
            assertEquals(3L, coachService.myWeek(monday).stream().filter(task -> "DONE".equals(task.getStatus())).count());

            record.setTrainingDate(monday.plusDays(1));
            recordService.update(fly.getId(), record);
            assertEquals(null, mapper.taskById(press.getTaskId()).getRecordId());
            assertEquals(2L, coachService.myWeek(monday).stream().filter(task -> "DONE".equals(task.getStatus())).count());
        } finally {
            BaseContext.clear();
        }
    }

    @Test
    @Transactional
    void coachEditsBothProgramSourcesWithoutDeletingCompletedTasks() {
        SysUser coach = temporaryUser();
        SysUser student = temporaryUser();
        users.updateRole(coach.getId(), "COACH");
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        try {
            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            CoachInvitation invitation = coachService.invite(student.getUsername());
            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            coachService.accept(invitation.getId());

            TrainingProgramDTO self = new TrainingProgramDTO();
            self.setName("个人计划");
            self.setGoal("MAINTAIN");
            TrainingProgramItemDTO personalRow = new TrainingProgramItemDTO();
            personalRow.setCategory("STRENGTH"); personalRow.setType("CHEST");
            self.setItems(List.of(personalRow));
            Long selfId = programService.create(self).getId();
            var before = coachService.myWeek(monday).stream().filter(row -> selfId.equals(row.getProgramId())).findFirst().orElseThrow();

            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            CoachProgramDTO editSelf = new CoachProgramDTO();
            editSelf.setName("个人调整计划");
            editSelf.setWeekStart(monday);
            CoachTaskDTO changed = new CoachTaskDTO();
            changed.setId(before.getProgramItemId()); changed.setCategory("STRENGTH"); changed.setType("BACK");
            editSelf.setTasks(List.of(changed));
            coachService.updateProgram(student.getId(), selfId, editSelf);
            var after = coachService.studentWeek(student.getId(), monday).stream().filter(row -> before.getId().equals(row.getId())).findFirst().orElseThrow();
            assertEquals("BACK", after.getType());
            assertEquals("BACK", coachService.studentPrograms(student.getId()).stream().filter(plan -> selfId.equals(plan.getId())).findFirst().orElseThrow().getItems().get(0).getType());

            CoachProgramDTO weekly = new CoachProgramDTO();
            weekly.setName("教练计划"); weekly.setWeekStart(monday);
            CoachTaskDTO first = new CoachTaskDTO(); first.setCategory("CARDIO"); first.setType("INCLINE");
            CoachTaskDTO second = new CoachTaskDTO(); second.setCategory("STRENGTH"); second.setType("LEG");
            weekly.setTasks(List.of(first, second));
            Long weeklyId = coachService.createProgram(student.getId(), weekly);
            var rows = coachService.studentWeek(student.getId(), monday).stream().filter(row -> weeklyId.equals(row.getProgramId())).toList();
            Long completedTaskId = rows.stream().filter(row -> "INCLINE".equals(row.getType())).findFirst().orElseThrow().getId();
            Long pendingTaskId = rows.stream().filter(row -> "LEG".equals(row.getType())).findFirst().orElseThrow().getId();

            BaseContext.setCurrentId(student.getId());
            BaseContext.setRole("USER");
            TrainingRecordDTO record = new TrainingRecordDTO();
            record.setTitle("爬坡"); record.setCategory("CARDIO"); record.setType("INCLINE");
            record.setTrainingDate(LocalDate.now()); record.setDurationMinutes(30);
            var completedRecord = recordService.create(record);
            Long completedRecordId = completedRecord.getId();
            assertEquals(completedTaskId, completedRecord.getTaskId());
            // 同一周没有第二项爬坡任务时，新增记录只保留为训练记录。
            assertEquals(null, recordService.create(record).getTaskId());

            BaseContext.setCurrentId(coach.getId());
            BaseContext.setRole("COACH");
            CoachTaskDTO editPending = new CoachTaskDTO();
            editPending.setId(pendingTaskId); editPending.setCategory("STRENGTH"); editPending.setType("SHOULDER");
            weekly.setTasks(List.of(editPending));
            coachService.updateProgram(student.getId(), weeklyId, weekly);
            assertEquals(completedRecordId, mapper.taskById(completedTaskId).getRecordId());
            assertEquals("INCLINE", mapper.taskById(completedTaskId).getType());
            assertEquals("SHOULDER", mapper.taskById(pendingTaskId).getType());
        } finally {
            BaseContext.clear();
        }
    }
}
