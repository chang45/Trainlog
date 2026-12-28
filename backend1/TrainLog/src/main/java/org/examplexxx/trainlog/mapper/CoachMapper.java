package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.CoachInvitation;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.entity.TrainingProgram;
import org.examplexxx.trainlog.vo.CoachStudentVO;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 教练业务数据访问，SQL 统一放在 XML。 */
public interface CoachMapper {
    int invite(CoachInvitation invitation);
    CoachInvitation invitation(@Param("id") Long id);
    CoachInvitation lockInvitation(@Param("id") Long id);
    List<CoachInvitation> invitationsForStudent(@Param("studentId") Long studentId);
    List<CoachInvitation> invitationsForCoach(@Param("coachId") Long coachId);
    int changeInvitation(@Param("id") Long id, @Param("status") String status);
    int pendingInvitation(@Param("coachId") Long coachId, @Param("studentId") Long studentId);
    int insertRelation(CoachRelation relation);
    CoachRelation activeRelation(@Param("coachId") Long coachId, @Param("studentId") Long studentId);
    CoachRelation relationById(@Param("id") Long id);
    CoachRelation activeStudentRelation(@Param("studentId") Long studentId);
    int endRelation(@Param("id") Long id, @Param("studentId") Long studentId);
    int endAllForCoach(@Param("coachId") Long coachId);
    int rejectPendingForCoach(@Param("coachId") Long coachId);
    int updatePermissions(@Param("id") Long id, @Param("studentId") Long studentId,
                          @Param("diet") boolean diet, @Param("body") boolean body);
    int insertProgram(TrainingProgram program);
    TrainingProgram coachProgram(@Param("id") Long id, @Param("studentId") Long studentId,
                                 @Param("coachId") Long coachId);
    TrainingProgram editableProgramForUpdate(@Param("id") Long id, @Param("studentId") Long studentId,
                                            @Param("coachId") Long coachId, @Param("relationId") Long relationId);
    int updateProgram(TrainingProgram program);
    List<WeeklyTaskVO> programWeekForUpdate(@Param("studentId") Long studentId, @Param("programId") Long programId,
                                          @Param("weekStart") LocalDate weekStart);
    int updatePendingTask(WeeklyTaskVO task);
    int syncPendingPersonalTasks(@Param("item") org.examplexxx.trainlog.entity.TrainingProgramItem item,
                                 @Param("from") LocalDate from);
    int deletePendingByItemFrom(@Param("itemId") Long itemId, @Param("from") LocalDate from);
    int insertTask(WeeklyTaskVO task);
    WeeklyTaskVO taskById(@Param("id") Long id);
    Long nextMatchingTask(@Param("studentId") Long studentId, @Param("weekStart") LocalDate weekStart,
                          @Param("date") LocalDate date, @Param("currentWeek") LocalDate currentWeek,
                          @Param("category") String category, @Param("type") String type);
    WeeklyTaskVO taskForUpdate(@Param("id") Long id);
    List<WeeklyTaskVO> weekTasks(@Param("studentId") Long studentId, @Param("weekStart") LocalDate weekStart);
    List<WeeklyTaskVO> rangeTasks(@Param("studentId") Long studentId,
                                  @Param("from") LocalDate from, @Param("to") LocalDate to);
    int deleteTask(@Param("id") Long id, @Param("relationId") Long relationId);
    int deletePendingByItem(@Param("itemId") Long itemId);
    int deletePendingByProgram(@Param("programId") Long programId);
    int deletePendingByRelation(@Param("relationId") Long relationId);
    int deletePendingForCoach(@Param("coachId") Long coachId);
    int insertCompletion(@Param("taskId") Long taskId, @Param("recordId") Long recordId);
    Long dailyCompletion(@Param("studentId") Long studentId, @Param("date") LocalDate date,
                         @Param("type") String type);
    Long replacementRecord(@Param("studentId") Long studentId, @Param("date") LocalDate date,
                           @Param("type") String type, @Param("excludedId") Long excludedId);
    WeeklyTaskVO taskByRecord(@Param("recordId") Long recordId);
    int deleteCompletionByRecord(@Param("recordId") Long recordId);
    List<CoachStudentVO> students(@Param("coachId") Long coachId, @Param("weekStart") LocalDate weekStart);
    int materializePersonalWeek(@Param("studentId") Long studentId, @Param("weekStart") LocalDate weekStart,
                                @Param("now") LocalDateTime now);
}
