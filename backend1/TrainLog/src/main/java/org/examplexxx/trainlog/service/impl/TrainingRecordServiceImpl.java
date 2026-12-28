package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.constant.TrainingCalorieConstant;

import org.examplexxx.trainlog.enums.TrainingType;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.dto.TrainingRecordQueryDTO;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.WorkoutMapper;
import org.examplexxx.trainlog.utils.WorkoutRecordUtil;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.examplexxx.trainlog.service.CoachService;
import org.springframework.transaction.annotation.Transactional;
import org.examplexxx.trainlog.result.PageResult;
import org.examplexxx.trainlog.service.TrainingRecordService;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import org.examplexxx.trainlog.vo.TrainingStatsVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class TrainingRecordServiceImpl implements TrainingRecordService {

    public TrainingRecordServiceImpl(TrainingRecordMapper trainingRecordMapper, CoachService coachService, AuthMapper authMapper, WorkoutMapper workoutMapper) {
        this.trainingRecordMapper = trainingRecordMapper;
        this.coachService = coachService;
        this.authMapper = authMapper;
        this.workoutMapper = workoutMapper;
    }


    private final TrainingRecordMapper trainingRecordMapper;
    private final CoachService coachService;
    private final AuthMapper authMapper;
    private final WorkoutMapper workoutMapper;

    @Override
    @Transactional
    public TrainingRecordVO create(TrainingRecordDTO dto) {
        Long userId =currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        TrainingRecord record = new TrainingRecord();
        WorkoutRecordUtil.normalizeSets(dto);
        apply(dto, record);
        record.setUserId(userId);
        record.setCreatedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        trainingRecordMapper.insert(record);
        saveWorkoutDetail(dto, record);
        Long taskId = coachService.linkRecord(record.getId(), userId, dto.getTaskId(), record.getTrainingDate(),
                record.getCategory(), record.getType());
        TrainingRecordVO vo = TrainingRecordVO.from(record);
        vo.setTaskId(taskId);
        WorkoutRecordUtil.enrich(workoutMapper, List.of(vo));
        return vo;
    }

    @Override
    public PageResult<TrainingRecordVO> page(TrainingRecordQueryDTO query) {
        Long userId = currentUserId();
        TrainingRecordQueryDTO q = query == null ? new TrainingRecordQueryDTO() : query;
        q.setPage(q.normalizedPage());
        q.setSize(q.normalizedSize());

        long total = trainingRecordMapper.countPage(userId, q);
        List<TrainingRecordVO> items = new ArrayList<>();
        if (total > 0) {
            for (TrainingRecord record : trainingRecordMapper.findPage(userId, q)) {
                items.add(TrainingRecordVO.from(record));
            }
        }
        WorkoutRecordUtil.enrich(workoutMapper, items);
        return PageResult.of(items, total, q.getSize());
    }

    @Override
    @Transactional
    public TrainingRecordVO update(Long id, TrainingRecordDTO dto) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        if (id == null) {
            throw new BizException(ErrorCode.RECORD_ID_REQUIRED);
        }
        TrainingRecord record = trainingRecordMapper.findById(id, userId);
        if (record == null) {
            throw new BizException(ErrorCode.RECORD_NOT_FOUND);
        }
        LocalDate previousDate = record.getTrainingDate();
        String previousType = record.getType();
        // 旧客户端未提交逐组字段时保留已存在的明细，除非改为有氧训练。
        if (dto != null && dto.getSetDetails() == null && TrainingType.find(dto.getType())
                .map(t -> "STRENGTH".equals(t.getCategory())).orElse(false)) {
            dto.setSetDetails(workoutMapper.sets(List.of(id)));
        }
        WorkoutRecordUtil.normalizeSets(dto);
        apply(dto, record);
        if (!Objects.equals(previousDate, record.getTrainingDate()) || !Objects.equals(previousType, record.getType())) {
            coachService.releaseRecord(id, userId, previousDate, previousType);
        }
        record.setUpdatedAt(LocalDateTime.now());
        trainingRecordMapper.update(record);
        if (!Objects.equals(previousDate, record.getTrainingDate())) {
            workoutMapper.assignSession(id, null);
        }
        saveWorkoutDetail(dto, record);
        Long taskId = coachService.reconcileRecord(id, userId, dto.getTaskId(), record.getTrainingDate(),
                record.getCategory(), record.getType());
        TrainingRecordVO vo = TrainingRecordVO.from(record);
        vo.setTaskId(taskId);
        WorkoutRecordUtil.enrich(workoutMapper, List.of(vo));
        return vo;
    }

    private void saveWorkoutDetail(TrainingRecordDTO dto, TrainingRecord record) {
        if (dto.getExerciseId() != null) {
            String category = workoutMapper.exerciseCategory(dto.getExerciseId());
            if (category == null || !category.equals(record.getCategory()))
                throw new BizException(ErrorCode.FIELD_INVALID, "动作库项目");
            workoutMapper.setExercise(record.getId(), dto.getExerciseId());
        } else {
            // 清除失效或与新分类不兼容的动作引用，保留会话关联。
            var details = workoutMapper.details(List.of(record.getId()));
            if (!details.isEmpty() && details.get(0).getExerciseId() != null
                    && !Objects.equals(workoutMapper.exerciseCategory(details.get(0).getExerciseId()), record.getCategory())) {
                workoutMapper.setExercise(record.getId(), null);
            }
        }
        if (dto.getSetDetails() != null || "CARDIO".equals(record.getCategory())) {
            workoutMapper.deleteSets(record.getId());
            if ("STRENGTH".equals(record.getCategory()) && dto.getSetDetails() != null && !dto.getSetDetails().isEmpty())
                workoutMapper.insertSets(record.getId(), dto.getSetDetails());
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        TrainingRecord record = id == null ? null : trainingRecordMapper.findById(id, userId);
        if (record == null) {
            throw new BizException(ErrorCode.RECORD_NOT_FOUND);
        }
        coachService.releaseRecord(id, userId, record.getTrainingDate(), record.getType());
        if (trainingRecordMapper.delete(id, userId) == 0) {
            throw new BizException(ErrorCode.RECORD_NOT_FOUND);
        }
    }

    @Override
    public TrainingStatsVO stats(int days) {
        Long userId = currentUserId();
        int span = Math.min(Math.max(days, 1), 365);
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(span - 1L);

        TrainingStatsVO stats = trainingRecordMapper.totals(userId, from, to);
        if (stats == null) {
            stats = new TrainingStatsVO();
        }

        // SQL 只会返回有记录的日期，这里补零，保证前端柱状图每天都有柱子
        Map<LocalDate, TrainingStatsVO.DailyStat> byDate = new HashMap<>();
        for (TrainingStatsVO.DailyStat item : trainingRecordMapper.daily(userId, from, to)) {
            byDate.put(item.getDate(), item);
        }
        List<TrainingStatsVO.DailyStat> filled = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            TrainingStatsVO.DailyStat item = byDate.get(date);
            filled.add(item != null ? item : new TrainingStatsVO.DailyStat(date, 0, 0, 0));
        }
        stats.setDaily(filled);
        stats.setByType(trainingRecordMapper.byType(userId, from, to));
        stats.setStreakDays(streak(userId));
        if (stats.getTotalDistanceKm() == null) {
            stats.setTotalDistanceKm(BigDecimal.ZERO);
        }
        return stats;
    }

    /**
     * 连续打卡：今天有记录就从今天往前数，今天没有就从昨天开始数（不打断连续）。
     */
    private int streak(Long userId) {
        List<LocalDate> dates = trainingRecordMapper.recentDates(userId);
        if (dates == null || dates.isEmpty()) {
            return 0;
        }
        Set<LocalDate> recorded = new HashSet<>(dates);
        LocalDate cursor = LocalDate.now();
        if (!recorded.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        int count = 0;
        while (recorded.contains(cursor)) {
            count++;
            cursor = cursor.minusDays(1);
        }
        return count;
    }

    /**
     * 校验入参并写入实体。力量训练和 有氧训练 的量化字段互斥：
     * 力量 -> sets/reps/weight，有氧 -> distance。
     */
    private void apply(TrainingRecordDTO dto, TrainingRecord record) {
        if (dto == null) {
            throw new BizException(ErrorCode.BODY_REQUIRED);
        }
        String title = dto.getTitle() == null ? "" : dto.getTitle().trim();
        if (title.isEmpty()) {
            throw new BizException(ErrorCode.TITLE_REQUIRED);
        }
        if (title.length() > 80) {
            throw new BizException(ErrorCode.TITLE_TOO_LONG);
        }
        if (dto.getTrainingDate() == null) {
            throw new BizException(ErrorCode.TRAINING_DATE_REQUIRED);
        }
        if (dto.getDurationMinutes() == null || dto.getDurationMinutes() < 1) {
            throw new BizException(ErrorCode.DURATION_TOO_SHORT);
        }
        if (dto.getDurationMinutes() > 1440) throw new BizException(ErrorCode.FIELD_INVALID, "训练时长");
        if (dto.getIntensity() != null && (dto.getIntensity() < 1 || dto.getIntensity() > 10)) {
            throw new BizException(ErrorCode.INTENSITY_RANGE);
        }
        if (dto.getCalories() != null && dto.getCalories() < 0) {
            throw new BizException(ErrorCode.CALORIES_NEGATIVE);
        }
        if (dto.getNotes() != null && dto.getNotes().length() > 500) {
            throw new BizException(ErrorCode.NOTES_TOO_LONG);
        }

        TrainingType type = TrainingType.find(dto.getType())
                .orElseThrow(() -> new BizException(ErrorCode.UNKNOWN_TRAINING_TYPE));
        if (dto.getCategory() != null && !dto.getCategory().isBlank()
                && !type.getCategory().equalsIgnoreCase(dto.getCategory().trim())) {
            throw new BizException(ErrorCode.CATEGORY_TYPE_MISMATCH);
        }

        record.setTitle(title);
        record.setCategory(type.getCategory());
        record.setType(type.name());
        record.setTrainingDate(dto.getTrainingDate());
        record.setDurationMinutes(dto.getDurationMinutes());
        record.setCalories(dto.getCalories());
        // 与训练记录在同一个事务中持久化待估算状态。手工热量优先，更新时旧任务失效。
        record.setCalorieStatus(dto.getCalories() == null ? TrainingCalorieConstant.PENDING : TrainingCalorieConstant.READY);
        record.setCalorieSource(dto.getCalories() == null ? null : TrainingCalorieConstant.MANUAL);
        record.setCalorieJobId(dto.getCalories() == null ? UUID.randomUUID().toString() : null);
        record.setCalorieAttempts(0);
        record.setIntensity(dto.getIntensity());
        record.setNotes(dto.getNotes() == null ? null : dto.getNotes().trim());

        if ("STRENGTH".equals(type.getCategory())) {
            if (dto.getSets() == null || dto.getSets() < 1) {
                throw new BizException(ErrorCode.STRENGTH_SETS_REQUIRED);
            }
            if (dto.getReps() == null || dto.getReps() < 1) {
                throw new BizException(ErrorCode.STRENGTH_REPS_REQUIRED);
            }
            if (dto.getWeightKg() != null && dto.getWeightKg().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.WEIGHT_NEGATIVE);
            }
            record.setSets(dto.getSets());
            record.setReps(dto.getReps());
            record.setWeightKg(dto.getWeightKg());
            record.setDistanceKm(null);
        } else {
            if (dto.getDistanceKm() != null && dto.getDistanceKm().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.DISTANCE_NEGATIVE);
            }
            record.setDistanceKm(dto.getDistanceKm());
            record.setSets(null);
            record.setReps(null);
            record.setWeightKg(null);
        }
    }

    @Override
    public byte[] exportCsv(LocalDate from, LocalDate to) {
        Long userId = currentUserId();
        List<TrainingRecord> records = trainingRecordMapper.findAll(userId, from, to);

        StringBuilder sb = new StringBuilder();
        sb.append("训练日期,项目,大类,类型,时长(分钟),距离(km),组数,次数,重量(kg),热量(kcal),强度,备注\n");
        for (TrainingRecord record : records) {
            sb.append(csv(record.getTrainingDate()))
                    .append(',').append(csv(record.getTitle()))
                    .append(',').append(csv(record.getCategory()))
                    .append(',').append(csv(record.getType()))
                    .append(',').append(csv(record.getDurationMinutes()))
                    .append(',').append(csv(record.getDistanceKm()))
                    .append(',').append(csv(record.getSets()))
                    .append(',').append(csv(record.getReps()))
                    .append(',').append(csv(record.getWeightKg()))
                    .append(',').append(csv(record.getCalories()))
                    .append(',').append(csv(record.getIntensity()))
                    .append(',').append(csv(record.getNotes()))
                    .append('\n');
        }
        // UTF-8 BOM，Excel 打开中文不乱码
        return ("\uFEFF" + sb).getBytes(StandardCharsets.UTF_8);
    }

    /** CSV 字段转义：含逗号/引号/换行时用双引号包起来 */
    private static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return userId;
    }
}
