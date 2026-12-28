package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.CoachConstant;
import org.examplexxx.trainlog.constant.WorkoutConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.dto.TrainingSetDTO;
import org.examplexxx.trainlog.dto.WorkoutSessionDTO;
import org.examplexxx.trainlog.entity.WorkoutSession;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.TrainingType;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.WorkoutMapper;
import org.examplexxx.trainlog.service.*;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.examplexxx.trainlog.utils.WorkoutRecordUtil;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import org.examplexxx.trainlog.vo.WorkoutSessionVO;
import org.examplexxx.trainlog.vo.WorkoutInsightsVO.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.annotation.Transactional;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.stream.Collectors;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

@Service
public class WorkoutServiceImpl implements WorkoutService {
    private final WorkoutMapper mapper;
    private final AuthMapper auth;
    private final TrainingRecordService records;
    private final CoachService coach;
    private final AchievementService achievements;

    public WorkoutServiceImpl(WorkoutMapper mapper, AuthMapper auth, TrainingRecordService records,
                              CoachService coach, AchievementService achievements) {
        this.mapper = mapper;
        this.auth = auth;
        this.records = records;
        this.coach = coach;
        this.achievements = achievements;
    }

    private Long userId() {
        Long user = BaseContext.getCurrentId();
        if (user == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        return user;
    }

    @Override
    @Transactional
    public WorkoutSessionVO save(WorkoutSessionDTO dto) {
        Long user = userId();
        if (dto == null || dto.getTrainingDate() == null || dto.getClientId() == null
                || !dto.getClientId().matches("[A-Za-z0-9_-]{8,64}") || dto.getRecords() == null
                || dto.getRecords().isEmpty() || dto.getRecords().size() > WorkoutConstant.MAX_EXERCISES
                || dto.getTitle() == null || dto.getTitle().isBlank() || dto.getTitle().trim().length() > 80)
            throw new BizException(ErrorCode.FIELD_INVALID, "训练会话");
        UserWriteLockUtil.lock(auth, user);
        String hash = fingerprint(dto);
        // 客户端重试同一个会话编号时返回已保存的数据，不重复写入训练动作。
        WorkoutSession previous = mapper.sessionByClient(user, dto.getClientId());
        if (previous != null) {
            if (!hash.equals(previous.getRequestHash())) throw new BizException(ErrorCode.FIELD_INVALID, "会话已提交，请开始新会话");
            return session(previous.getId());
        }
        WorkoutSession session = new WorkoutSession();
        session.setUserId(user);
        session.setClientId(dto.getClientId());
        session.setRequestHash(hash);
        session.setTitle(dto.getTitle().trim());
        session.setTrainingDate(dto.getTrainingDate());
        mapper.insertSession(session);
        for (TrainingRecordDTO source : dto.getRecords()) {
            if (source == null) throw new BizException(ErrorCode.BODY_REQUIRED);
            TrainingRecordDTO row = new TrainingRecordDTO();
            BeanUtils.copyProperties(source, row);
            if (source.getSetDetails() != null) row.setSetDetails(source.getSetDetails().stream().map(set -> {
                if (set == null) return null;
                TrainingSetDTO copy = new TrainingSetDTO();
                BeanUtils.copyProperties(set, copy);
                return copy;
            }).toList());
            row.setTrainingDate(dto.getTrainingDate());
            row.setTaskId(null);
            TrainingRecordVO saved = records.create(row);
            mapper.assignSession(saved.getId(), session.getId());
        }
        return session(session.getId());
    }

    private String fingerprint(WorkoutSessionDTO dto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(dto.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override public List<WorkoutSessionVO> sessions() { return mapper.sessions(userId()); }

    @Override
    public WorkoutSessionVO session(Long id) {
        Long user = userId();
        WorkoutSessionVO result = mapper.sessionById(user, id);
        if (result == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        List<TrainingRecordVO> items = mapper.sessionRecords(user, id).stream().map(TrainingRecordVO::from).toList();
        WorkoutRecordUtil.enrich(mapper, items);
        result.setRecords(items);
        return result;
    }

    @Override public List<PersonalRecord> personalRecords() { return mapper.personalRecords(userId()); }

    @Override public List<ExerciseTrendPoint> exerciseTrend(Long exerciseId, String title, LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to) || to.isAfter(from.plusDays(366)))
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        if (exerciseId == null && (title == null || title.isBlank() || title.length() > 80))
            throw new BizException(ErrorCode.FIELD_INVALID, "动作名称");
        return mapper.exerciseTrend(userId(), exerciseId, title == null ? null : title.trim(), from, to);
    }

    @Override public List<CalendarDay> calendar(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to) || to.isAfter(from.plusDays(62)))
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        return mapper.calendar(userId(), from, to);
    }

    private LocalDate monday() { return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); }

    @Override
    public String weeklySummary() {
        LocalDate start = monday();
        LocalDate today = LocalDate.now();
        List<CalendarDay> current = calendar(start, today);
        List<CalendarDay> previous = calendar(start.minusWeeks(1), start.minusDays(1));
        var tasks = coach.myWeek(start);
        int minutes = current.stream().mapToInt(CalendarDay::getMinutes).sum();
        int previousMinutes = previous.stream().mapToInt(CalendarDay::getMinutes).sum();
        long days = current.stream().map(CalendarDay::getTrainingDate).distinct().count();
        var byType = current.stream().collect(Collectors.groupingBy(CalendarDay::getType, Collectors.summingInt(CalendarDay::getMinutes)));
        String types = byType.entrySet().stream().map(e -> label(e.getKey()) + " " + e.getValue() + "分钟").collect(Collectors.joining("、"));
        long done = tasks.stream().filter(t -> t.getRecordId() != null).count();
        return "请根据以下实际记录生成本周训练报告，说明进展、训练分布和恢复情况，并提出适度、可执行的下周建议。"
                + "不要虚构未记录的数据或给出极端训练、饮食建议。本周(" + start + "至" + today + ")训练" + days + "天，共"
                + minutes + "分钟；各类型：" + (types.isBlank() ? "暂无" : types) + "；上周全周" + previousMinutes
                + "分钟；周任务完成" + done + "/" + tasks.size() + "项。当前周尚未结束时按实际天数说明。";
    }

    private String label(String type) {
        return TrainingType.find(type).map(TrainingType::getLabel).orElse(type == null ? "训练" : type);
    }

    @Override
    @Transactional
    public List<Notification> syncNotifications() {
        Long user = userId();
        UserWriteLockUtil.lock(auth, user);
        LocalDate week = monday();
        LocalDate today = LocalDate.now();
        for (var task : mapper.upcomingCoachTasks(user, week.minusWeeks(1), week.plusWeeks(1))) {
            String key = task.getProgramId() == null ? "coach-task-" + task.getId()
                    : "coach-program-" + task.getProgramId() + "-" + task.getWeekStart();
            mapper.addNotification(user, key, WorkoutConstant.COACH, "教练训练计划",
                    (task.getProgramName() == null ? "教练安排了训练任务" : task.getProgramName())
                            + " · " + task.getWeekStart() + " 当周", "/plan");
        }
        for (var item : achievements.list()) {
            if (item.isUnlocked()) mapper.addNotification(user, "achievement-" + item.getCode(),
                    WorkoutConstant.ACHIEVEMENT, "成就解锁", item.getTitle(), "/achievements");
        }
        for (var task : coach.myWeek(week)) {
            LocalDate due = task.getScheduledDate() == null ? week.plusDays(6) : task.getScheduledDate();
            if (!CoachConstant.DONE.equals(task.getStatus()) && today.equals(due))
                mapper.addNotification(user, "reminder-" + task.getId() + "-" + due, WorkoutConstant.REMINDER,
                        "今日训练提醒", label(task.getType()) + "任务尚未完成", "/plan");
        }
        return mapper.notifications(user);
    }

    @Override public List<Notification> notifications() { return mapper.notifications(userId()); }
    @Override public int unreadCount() { return mapper.unreadCount(userId()); }
    @Override @Transactional public void markRead(Long id) { mapper.markRead(userId(), id); }
}
