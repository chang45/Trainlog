package org.examplexxx.trainlog;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.*;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestConstructor;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class WorkoutIntegrationTests {
    private final WorkoutService workouts;
    private final AuthMapper users;
    private final TrainingProgramService programs;
    private final CoachService coach;
    WorkoutIntegrationTests(WorkoutService workouts,AuthMapper users,TrainingProgramService programs,CoachService coach) {
        this.workouts=workouts; this.users=users; this.programs=programs; this.coach=coach;
    }
    private TrainingSetDTO set(int reps,int kg) {
        TrainingSetDTO s=new TrainingSetDTO(); s.setReps(reps); s.setWeightKg(BigDecimal.valueOf(kg)); s.setRestSeconds(60); return s;
    }
    private TrainingRecordDTO record(String title,int minutes,List<TrainingSetDTO> sets) {
        TrainingRecordDTO dto=new TrainingRecordDTO(); dto.setTitle(title); dto.setCategory("STRENGTH");
        dto.setType("CHEST"); dto.setDurationMinutes(minutes); dto.setSetDetails(sets); return dto;
    }
    @Test @Transactional
    void sessionRetriesSetsPersonalRecordsCalendarWeeklyTotalsAndNotifications() {
        SysUser user=new SysUser(); user.setUsername("workout-test-"+UUID.randomUUID().toString().substring(0,12));
        user.setPasswordHash("test-only-disabled-login"); user.setEnabled(1); user.setCreatedAt(LocalDateTime.now()); user.setLoginCount(0);
        users.insert(user);
        BaseContext.setCurrentId(user.getId()); BaseContext.setRole("USER");
        try {
            TrainingProgramDTO plan=new TrainingProgramDTO(); plan.setName("练胸计划"); plan.setGoal("MAINTAIN");
            TrainingProgramItemDTO a=new TrainingProgramItemDTO(); a.setCategory("STRENGTH"); a.setType("CHEST");
            TrainingProgramItemDTO b=new TrainingProgramItemDTO(); b.setCategory("STRENGTH"); b.setType("CHEST");
            plan.setItems(List.of(a,b)); programs.create(plan);
            LocalDate today=LocalDate.now();
            WorkoutSessionDTO dto=new WorkoutSessionDTO(); dto.setClientId(UUID.randomUUID().toString()); dto.setTrainingDate(today); dto.setTitle("胸部训练会话");
            dto.setRecords(List.of(record("杠铃卧推",20,List.of(set(8,60),set(6,65))),
                    record("杠铃卧推",15,List.of(set(5,60)))));
            var saved=workouts.save(dto);
            assertEquals(2,saved.getRecordCount());
            assertEquals(35,saved.getTotalMinutes());
            assertEquals(2,saved.getRecords().get(0).getSetDetails().size());
            assertEquals(saved.getId(),workouts.save(dto).getId());
            assertEquals(1,workouts.sessions().size());
            var week=coach.myWeek(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
            assertEquals(1,week.stream().filter(t->t.getRecordId()!=null).count());
            var completed=week.stream().filter(t->t.getRecordId()!=null).findFirst().orElseThrow();
            assertEquals(35,completed.getActualDuration());
            assertEquals(2,completed.getRecordCount());
            var pr=workouts.personalRecords().get(0);
            assertEquals(0,pr.getMaxWeight().compareTo(BigDecimal.valueOf(65)));
            assertEquals(0,pr.getMaxVolume().compareTo(BigDecimal.valueOf(870)));
            assertEquals(0,pr.getTotalVolume().compareTo(BigDecimal.valueOf(1170)));
            var trend=workouts.exerciseTrend(null,"杠铃卧推",today,today);
            assertEquals(1,trend.size());
            assertEquals(0,trend.get(0).getMaxWeight().compareTo(BigDecimal.valueOf(65)));
            assertEquals(0,trend.get(0).getVolume().compareTo(BigDecimal.valueOf(1170)));
            assertEquals(19L,trend.get(0).getReps());
            assertEquals(3L,trend.get(0).getSets());
            assertEquals(2,workouts.calendar(today,today).get(0).getRecordCount());
            assertTrue(workouts.weeklySummary().contains("35分钟"));
            var one=workouts.syncNotifications();
            assertEquals(one.size(),workouts.syncNotifications().size());
            workouts.markRead(null);
            assertEquals(0,workouts.unreadCount());
        } finally { BaseContext.clear(); }
    }
}
