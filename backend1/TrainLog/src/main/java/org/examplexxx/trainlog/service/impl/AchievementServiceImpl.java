package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.examplexxx.trainlog.service.AchievementService;
import org.examplexxx.trainlog.vo.AchievementVO;
import org.examplexxx.trainlog.vo.TrainingStatsVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 成就徽章计算。
 *
 * <p>全部根据训练记录实时计算，不新增表：训练次数、累计时长、最大连续天数、
 * 类型覆盖数、单次最长时长。
 */
@Service
public class AchievementServiceImpl implements AchievementService {

    /** 训练类型总数（CHEST/SHOULDER/BACK/LEG/INCLINE/CYCLING/RUNNING） */
    private static final int TOTAL_TRAINING_TYPES = 7;

    private final TrainingRecordMapper trainingRecordMapper;

    public AchievementServiceImpl(TrainingRecordMapper trainingRecordMapper) {
        this.trainingRecordMapper = trainingRecordMapper;
    }

    @Override
    public List<AchievementVO> list() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }

        TrainingStatsVO totals = trainingRecordMapper.totals(userId, null, null);
        int sessions = totals == null ? 0 : totals.getSessions();
        int minutes = totals == null ? 0 : totals.getTotalMinutes();

        List<LocalDate> dates = trainingRecordMapper.recentDates(userId);
        int maxStreak = maxStreak(dates);

        List<TrainingStatsVO.TypeStat> byType = trainingRecordMapper.byType(userId, null, null);
        int typeCount = byType == null ? 0 : byType.size();

        List<TrainingRecord> all = trainingRecordMapper.findAll(userId, null, null);
        int longest = 0;
        for (TrainingRecord record : all) {
            if (record.getDurationMinutes() != null && record.getDurationMinutes() > longest) {
                longest = record.getDurationMinutes();
            }
        }

        List<AchievementVO> result = new ArrayList<>();
        result.add(achievement("FIRST_WORKOUT", "初次训练", "完成第一次训练", sessions, 1));
        result.add(achievement("TOTAL_10", "十次打卡", "累计训练 10 次", sessions, 10));
        result.add(achievement("TOTAL_50", "五十次打卡", "累计训练 50 次", sessions, 50));
        result.add(achievement("TOTAL_100", "百次打卡", "累计训练 100 次", sessions, 100));
        result.add(achievement("WEEK_STREAK", "连续 7 天", "连续训练 7 天", maxStreak, 7));
        result.add(achievement("MONTH_STREAK", "连续 30 天", "连续训练 30 天", maxStreak, 30));
        result.add(achievement("MINUTES_1000", "千分钟", "累计训练 1000 分钟", minutes, 1000));
        result.add(achievement("MINUTES_5000", "五千分钟", "累计训练 5000 分钟", minutes, 5000));
        result.add(achievement("TYPE_MASTER", "全能选手", "覆盖 7 种训练类型", typeCount, TOTAL_TRAINING_TYPES));
        result.add(achievement("LONG_SESSION", "持久战", "单次训练 120 分钟", longest, 120));
        return result;
    }

    private AchievementVO achievement(String code, String title, String description,
                                     int progress, int target) {
        AchievementVO vo = new AchievementVO();
        vo.setCode(code);
        vo.setTitle(title);
        vo.setDescription(description);
        vo.setProgress(progress);
        vo.setTarget(target);
        vo.setUnlocked(progress >= target);
        return vo;
    }

    /**
     * 最大连续打卡天数。dates 为降序的训练日期。
     */
    private int maxStreak(List<LocalDate> dates) {
        if (dates == null || dates.isEmpty()) {
            return 0;
        }
        int max = 1;
        int current = 1;
        for (int i = 1; i < dates.size(); i++) {
            LocalDate previous = dates.get(i - 1);
            LocalDate day = dates.get(i);
            if (previous.equals(day)) {
                continue;
            }
            if (previous.minusDays(1).equals(day)) {
                current++;
                max = Math.max(max, current);
            } else {
                current = 1;
            }
        }
        return max;
    }
}
