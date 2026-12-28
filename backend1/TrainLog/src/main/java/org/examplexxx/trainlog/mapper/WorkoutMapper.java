package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.dto.TrainingSetDTO;
import org.examplexxx.trainlog.entity.WorkoutSession;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.vo.WorkoutInsightsVO.*;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import org.examplexxx.trainlog.vo.WorkoutSessionVO;
import java.time.LocalDate;
import java.util.List;

public interface WorkoutMapper {
    int insertSession(WorkoutSession session);
    WorkoutSession sessionByClient(@Param("userId") Long userId, @Param("clientId") String clientId);
    WorkoutSessionVO sessionById(@Param("userId") Long userId, @Param("id") Long id);
    List<WorkoutSessionVO> sessions(@Param("userId") Long userId);
    List<TrainingRecord> sessionRecords(@Param("userId") Long userId, @Param("sessionId") Long sessionId);
    int assignSession(@Param("recordId") Long recordId, @Param("sessionId") Long sessionId);
    int setExercise(@Param("recordId") Long recordId, @Param("exerciseId") Long exerciseId);
    String exerciseCategory(@Param("exerciseId") Long exerciseId);
    List<RecordDetail> details(@Param("ids") List<Long> ids);
    List<TrainingSetDTO> sets(@Param("ids") List<Long> ids);
    int deleteSets(@Param("recordId") Long recordId);
    int insertSets(@Param("recordId") Long recordId, @Param("sets") List<TrainingSetDTO> sets);
    List<PersonalRecord> personalRecords(@Param("userId") Long userId);
    List<ExerciseTrendPoint> exerciseTrend(@Param("userId") Long userId, @Param("exerciseId") Long exerciseId,
        @Param("title") String title, @Param("from") LocalDate from, @Param("to") LocalDate to);
    List<CalendarDay> calendar(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
    List<WeeklyTaskVO> upcomingCoachTasks(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
    int addNotification(@Param("userId") Long userId, @Param("eventKey") String eventKey,
                        @Param("kind") String kind, @Param("title") String title,
                        @Param("body") String body, @Param("linkPath") String linkPath);
    List<Notification> notifications(@Param("userId") Long userId);
    int unreadCount(@Param("userId") Long userId);
    int markRead(@Param("userId") Long userId, @Param("id") Long id);
}
