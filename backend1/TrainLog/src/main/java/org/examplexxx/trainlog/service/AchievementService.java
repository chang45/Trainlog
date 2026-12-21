package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.vo.AchievementVO;

import java.util.List;

/**
 * 成就徽章：全部根据训练记录动态计算，不落库。
 */
public interface AchievementService {

    List<AchievementVO> list();
}
