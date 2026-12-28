package org.examplexxx.trainlog;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.CoachProgramDTO;
import org.examplexxx.trainlog.dto.CoachTaskDTO;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.TrainingProgram;
import org.examplexxx.trainlog.entity.TrainingProgramItem;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.mapper.TrainingProgramMapper;
import org.examplexxx.trainlog.mapper.TrainingProgramItemMapper;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.examplexxx.trainlog.service.impl.CoachServiceImpl;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 确认教练角色不能绕过绑定，训练记录只能关联合法的一项任务。 */
class CoachAccessTests {
    private final CoachMapper mapper = mock(CoachMapper.class);
    private final TrainingRecordMapper records = mock(TrainingRecordMapper.class);
    private final AuthMapper auth = mock(AuthMapper.class);
    private final TrainingProgramItemMapper items = mock(TrainingProgramItemMapper.class);
    private final CoachServiceImpl service = new CoachServiceImpl(mapper, auth, records,
            mock(TrainingProgramMapper.class), items);

    @BeforeEach
    void noDailyCompletionByDefault() {
        when(mapper.dailyCompletion(anyLong(), any(LocalDate.class), anyString())).thenReturn(null);
    }

    @AfterEach
    void clearContext() { BaseContext.clear(); }

    @Test
    void coachRoleAloneCannotReadStudent() {
        BaseContext.setCurrentId(10L);
        BaseContext.setRole("COACH");
        assertThrows(BizException.class, () -> service.studentRecords(20L,
                LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)));
        verifyNoInteractions(records);
    }

    @Test
    void revokedRoleCannotReadPreviouslyBoundStudent() {
        BaseContext.setCurrentId(10L);
        BaseContext.setRole("USER");
        assertThrows(BizException.class, () -> service.studentWeek(20L, LocalDate.of(2026, 12, 14)));
        verifyNoInteractions(mapper);
    }

    @Test
    void anotherStudentsTaskCannotBeCompleted() {
        WeeklyTaskVO task = new WeeklyTaskVO();
        task.setStudentId(20L);
        task.setWeekStart(LocalDate.of(2026, 12, 14));
        task.setCategory("CARDIO");
        task.setType("INCLINE");
        when(mapper.taskForUpdate(1L)).thenReturn(task);
        assertThrows(BizException.class, () -> service.linkRecord(8L, 21L, 1L,
                LocalDate.of(2026, 12, 16), "CARDIO", "INCLINE"));
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void alreadyCompletedTaskCannotConsumeAnotherRecord() {
        WeeklyTaskVO task = new WeeklyTaskVO();
        task.setStudentId(20L);
        task.setWeekStart(LocalDate.of(2026, 12, 14));
        task.setCategory("CARDIO");
        task.setType("INCLINE");
        task.setRecordId(7L);
        when(mapper.taskForUpdate(1L)).thenReturn(task);
        assertThrows(BizException.class, () -> service.linkRecord(8L, 20L, 1L,
                LocalDate.of(2026, 12, 16), "CARDIO", "INCLINE"));
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void automaticallyLinksOneMatchingTask() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        LocalDate week = LocalDate.of(2026, 12, 14);
        WeeklyTaskVO row = new WeeklyTaskVO();
        row.setId(1L);
        row.setStudentId(20L);
        row.setWeekStart(week);
        row.setCategory("CARDIO");
        row.setType("INCLINE");
        when(mapper.nextMatchingTask(eq(20L), eq(week), eq(date), any(LocalDate.class), eq("CARDIO"), eq("INCLINE"))).thenReturn(1L);
        when(mapper.taskForUpdate(1L)).thenReturn(row);
        assertEquals(1L, service.linkRecord(8L, 20L, null, date, "CARDIO", "INCLINE"));
        verify(mapper).materializePersonalWeek(eq(20L), eq(week), any());
        verify(mapper, times(1)).insertCompletion(1L, 8L);
    }

    @Test
    void keepsRecordWithoutCompletionWhenNoTaskMatches() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        when(mapper.nextMatchingTask(eq(20L), any(LocalDate.class), eq(date), any(LocalDate.class), eq("CARDIO"), eq("INCLINE"))).thenReturn(null);
        assertNull(service.linkRecord(8L, 20L, null, date, "CARDIO", "INCLINE"));
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void sameDayAndTypeDoesNotConsumeAnotherTask() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        when(mapper.dailyCompletion(20L, date, "CHEST")).thenReturn(1L);
        assertNull(service.linkRecord(9L, 20L, null, date, "STRENGTH", "CHEST"));
        verify(mapper, never()).nextMatchingTask(anyLong(), any(), any(), any(), anyString(), anyString());
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void explicitTaskCannotBypassDailyLimit() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        WeeklyTaskVO next = new WeeklyTaskVO();
        next.setId(2L);
        next.setStudentId(20L);
        next.setWeekStart(LocalDate.of(2026, 12, 14));
        next.setCategory("STRENGTH");
        next.setType("CHEST");
        when(mapper.taskForUpdate(2L)).thenReturn(next);
        when(mapper.dailyCompletion(20L, date, "CHEST")).thenReturn(1L);
        assertNull(service.linkRecord(9L, 20L, 2L, date, "STRENGTH", "CHEST"));
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void removingCreditedRecordTransfersCreditToSameDayTraining() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        WeeklyTaskVO current = new WeeklyTaskVO();
        current.setId(1L);
        when(mapper.taskByRecord(8L)).thenReturn(current);
        when(mapper.replacementRecord(20L, date, "CHEST", 8L)).thenReturn(9L);
        service.releaseRecord(8L, 20L, date, "CHEST");
        var order = inOrder(mapper);
        order.verify(mapper).deleteCompletionByRecord(8L);
        order.verify(mapper).insertCompletion(1L, 9L);
    }

    @Test
    void removingLastRecordReopensWeeklyTask() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        WeeklyTaskVO current = new WeeklyTaskVO();
        current.setId(1L);
        when(mapper.taskByRecord(8L)).thenReturn(current);
        when(mapper.replacementRecord(20L, date, "CHEST", 8L)).thenReturn(null);
        service.releaseRecord(8L, 20L, date, "CHEST");
        verify(mapper).deleteCompletionByRecord(8L);
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    @Test
    void editingUnchangedTrainingKeepsExistingCompletion() {
        LocalDate date = LocalDate.of(2026, 12, 16);
        WeeklyTaskVO row = new WeeklyTaskVO();
        row.setId(1L);
        row.setStudentId(20L);
        row.setWeekStart(LocalDate.of(2026, 12, 14));
        row.setCategory("CARDIO");
        row.setType("INCLINE");
        when(mapper.taskByRecord(8L)).thenReturn(row);
        assertEquals(1L, service.reconcileRecord(8L, 20L, null, date, "CARDIO", "INCLINE"));
        verify(mapper, never()).deleteCompletionByRecord(anyLong());
        verify(mapper, never()).insertCompletion(anyLong(), anyLong());
    }

    private void bindStudent() {
        BaseContext.setCurrentId(10L);
        BaseContext.setRole("COACH");
        CoachRelation relation = new CoachRelation();
        relation.setId(123L);
        when(mapper.activeRelation(10L, 20L)).thenReturn(relation);
        SysUser student = new SysUser();
        student.setEnabled(1);
        when(auth.findById(20L)).thenReturn(student);
        when(auth.lockById(20L)).thenReturn(student);
        SysUser coach = new SysUser();
        coach.setEnabled(1);
        coach.setRole("COACH");
        when(auth.findById(10L)).thenReturn(coach);
        when(auth.lockById(10L)).thenReturn(coach);
        when(mapper.updateProgram(any())).thenReturn(1);
    }

    private CoachTaskDTO task(String category, String type) {
        CoachTaskDTO result = new CoachTaskDTO();
        result.setCategory(category);
        result.setType(type);
        return result;
    }

    @Test
    void publishesAllRowsForCurrentWeekByDefault() {
        bindStudent();
        when(mapper.insertProgram(any(TrainingProgram.class))).thenAnswer(invocation -> {
            TrainingProgram program = invocation.getArgument(0);
            program.setId(55L);
            assertEquals(20L, program.getUserId());
            assertEquals("COACH", program.getSource());
            return 1;
        });
        CoachProgramDTO plan = new CoachProgramDTO();
        plan.setName("周训练计划");
        plan.setTasks(List.of(task("STRENGTH", "CHEST"), task("CARDIO", "INCLINE")));
        assertEquals(55L, service.createProgram(20L, plan));
        ArgumentCaptor<WeeklyTaskVO> rows = ArgumentCaptor.forClass(WeeklyTaskVO.class);
        verify(mapper, times(2)).insertTask(rows.capture());
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (WeeklyTaskVO row : rows.getAllValues()) {
            assertEquals(monday, row.getWeekStart());
            assertEquals(55L, row.getProgramId());
            assertEquals(123L, row.getCoachRelationId());
            assertEquals(20L, row.getStudentId());
            assertNull(row.getProgramItemId());
        }
    }

    @Test
    void rejectsWholePlanBeforeWritingIfAnyDateIsOutsideWeek() {
        bindStudent();
        CoachProgramDTO plan = new CoachProgramDTO();
        plan.setName("周训练计划");
        plan.setWeekStart(LocalDate.of(2026, 12, 14));
        CoachTaskDTO invalid = task("CARDIO", "INCLINE");
        invalid.setScheduledDate(LocalDate.of(2026, 12, 21));
        plan.setTasks(List.of(task("STRENGTH", "CHEST"), invalid));
        assertThrows(BizException.class, () -> service.createProgram(20L, plan));
        verify(mapper, never()).insertProgram(any());
        verify(mapper, never()).insertTask(any());
    }

    @Test
    void rejectsEmptyWeeklyPlan() {
        bindStudent();
        CoachProgramDTO plan = new CoachProgramDTO();
        plan.setName("空计划");
        plan.setTasks(List.of());
        assertThrows(BizException.class, () -> service.createProgram(20L, plan));
        verify(mapper, never()).insertProgram(any());
    }

    private LocalDate monday() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private TrainingProgram editableProgram(String source) {
        bindStudent();
        TrainingProgram program = new TrainingProgram();
        program.setId(55L);
        program.setUserId(20L);
        program.setSource(source);
        program.setVersion(0);
        when(mapper.editableProgramForUpdate(55L, 20L, 10L, 123L)).thenReturn(program);
        return program;
    }

    private WeeklyTaskVO weeklyRow(long id, Long recordId) {
        WeeklyTaskVO row = new WeeklyTaskVO();
        row.setId(id);
        row.setProgramId(55L);
        row.setStudentId(20L);
        row.setCoachRelationId(123L);
        row.setWeekStart(monday());
        row.setRecordId(recordId);
        return row;
    }

    private CoachProgramDTO editBody(CoachTaskDTO... rows) {
        CoachProgramDTO body = new CoachProgramDTO();
        body.setName("调整后的计划");
        body.setWeekStart(monday());
        body.setTasks(List.of(rows));
        return body;
    }

    @Test
    void coachCannotEditProgramOutsideStudentOwnership() {
        bindStudent();
        assertThrows(BizException.class, () -> service.updateProgram(20L, 55L, editBody(task("STRENGTH", "CHEST"))));
        verify(mapper, never()).updateProgram(any());
    }

    @Test
    void updatesPendingCoachRowsWithoutChangingCompletedRows() {
        editableProgram("COACH");
        WeeklyTaskVO done = weeklyRow(1L, 99L);
        WeeklyTaskVO pending = weeklyRow(2L, null);
        WeeklyTaskVO remove = weeklyRow(3L, null);
        when(mapper.programWeekForUpdate(20L, 55L, monday())).thenReturn(List.of(done, pending, remove));
        when(mapper.updatePendingTask(pending)).thenReturn(1);
        when(mapper.deleteTask(3L, 123L)).thenReturn(1);
        CoachTaskDTO changed = task("CARDIO", "RUNNING"); changed.setId(2L);
        service.updateProgram(20L, 55L, editBody(changed, task("STRENGTH", "BACK")));
        assertEquals("RUNNING", pending.getType());
        verify(mapper).updatePendingTask(pending);
        verify(mapper).deleteTask(3L, 123L);
        verify(mapper, never()).updatePendingTask(done);
        verify(mapper, never()).deleteTask(1L, 123L);
        verify(mapper).insertTask(any());
    }

    @Test
    void rejectsAttemptToChangeCompletedTask() {
        editableProgram("COACH");
        WeeklyTaskVO done = weeklyRow(1L, 99L);
        when(mapper.programWeekForUpdate(20L, 55L, monday())).thenReturn(List.of(done));
        CoachTaskDTO change = task("CARDIO", "RUNNING"); change.setId(1L);
        assertThrows(BizException.class, () -> service.updateProgram(20L, 55L, editBody(change)));
        verify(mapper, never()).updatePendingTask(any());
        verify(mapper, never()).updateProgram(any());
    }

    @Test
    void editsStudentTemplateAndOnlySynchronizesPendingCurrentAndFutureTasks() {
        editableProgram("SELF");
        TrainingProgramItem locked = new TrainingProgramItem(); locked.setId(1L);
        TrainingProgramItem pending = new TrainingProgramItem(); pending.setId(2L);
        TrainingProgramItem remove = new TrainingProgramItem(); remove.setId(3L);
        WeeklyTaskVO done = weeklyRow(9L, 99L); done.setProgramItemId(1L);
        when(items.findByProgramForUpdate(55L)).thenReturn(List.of(locked, pending, remove));
        when(mapper.programWeekForUpdate(20L, 55L, monday())).thenReturn(List.of(done));
        CoachTaskDTO changed = task("CARDIO", "RUNNING"); changed.setId(2L);
        service.updateProgram(20L, 55L, editBody(changed));
        assertEquals("RUNNING", pending.getType());
        verify(items).replaceForCoach(pending);
        verify(mapper).syncPendingPersonalTasks(pending, monday());
        verify(mapper).deletePendingByItemFrom(3L, monday());
        verify(items).delete(3L, 55L);
        verify(items, never()).replaceForCoach(locked);
        verify(items, never()).delete(1L, 55L);
    }
}
