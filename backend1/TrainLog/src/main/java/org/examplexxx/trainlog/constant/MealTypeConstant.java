package org.examplexxx.trainlog.constant;

import java.util.Set;

/**
 * 餐次类型常量（对应数据库 diet_record.meal_type）。
 */
public final class MealTypeConstant {

    private MealTypeConstant() {
    }

    public static final String BREAKFAST = "BREAKFAST";
    public static final String LUNCH = "LUNCH";
    public static final String DINNER = "DINNER";

    /** 所有合法餐次，用于入参校验 */
    public static final Set<String> ALL = Set.of(BREAKFAST, LUNCH, DINNER);

    /** 英文餐次 -> 中文标签（无法识别返回“未指定”） */
    public static String labelOf(String mealType) {
        if (mealType == null || mealType.isBlank()) {
            return "未指定";
        }
        String code = mealType.trim().toUpperCase(java.util.Locale.ROOT);
        switch (code) {
            case BREAKFAST:
                return "早餐";
            case LUNCH:
                return "午餐";
            case DINNER:
                return "晚餐";
            default:
                return "未指定";
        }
    }
}
