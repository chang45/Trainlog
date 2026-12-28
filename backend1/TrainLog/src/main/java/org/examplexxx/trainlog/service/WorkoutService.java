package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.WorkoutSessionDTO;
import org.examplexxx.trainlog.vo.WorkoutSessionVO;
import org.examplexxx.trainlog.vo.WorkoutInsightsVO.*;
import java.time.LocalDate;
import java.util.List;

public interface WorkoutService {
    WorkoutSessionVO save(WorkoutSessionDTO dto);
    List<WorkoutSessionVO> sessions();
    WorkoutSessionVO session(Long id);
    List<PersonalRecord> personalRecords();
    List<ExerciseTrendPoint> exerciseTrend(Long exerciseId, String title, LocalDate from, LocalDate to);
    List<CalendarDay> calendar(LocalDate from, LocalDate to);
    String weeklySummary();
    List<Notification> syncNotifications();
    List<Notification> notifications();
    int unreadCount();
    void markRead(Long id);
}
