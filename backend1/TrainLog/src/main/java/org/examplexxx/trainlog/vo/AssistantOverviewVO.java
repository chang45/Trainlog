package org.examplexxx.trainlog.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * AI 助手数据概览（欢迎页卡片用）。
 */
@Data
public class AssistantOverviewVO {

    private String nickname;

    private Integer age;

    /** MALE / FEMALE */
    private String gender;

    private BigDecimal heightCm;

    private BigDecimal weightKg;

    /** 每日热量目标 */
    private Integer dailyCalories;

    /** 每日蛋白目标 */
    private Integer proteinNormal;

    /** 最近 7 天训练次数 */
    private int trainingSessions;

    /** 最近 7 天训练分钟 */
    private int trainingMinutes;

    /** 最近 7 天消耗 */
    private int trainingCalories;

    /** 最近 7 天距离 */
    private BigDecimal trainingDistanceKm;

    /** 最近 7 天有饮食记录的天数 */
    private int dietDays;

    /** 日均热量 */
    private int dietAvgCalories;

    /** 日均蛋白 */
    private int dietAvgProtein;
}
