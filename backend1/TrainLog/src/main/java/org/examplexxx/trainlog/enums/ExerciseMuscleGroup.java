package org.examplexxx.trainlog.enums;

/** 动作库的主要目标肌群，统一约束力量和有氧分类。 */
public enum ExerciseMuscleGroup {
    CHEST, BACK, SHOULDER, ARM, LEG, HIPS, CORE, CARDIO;

    public String getCategory() {
        return this == CARDIO ? "CARDIO" : "STRENGTH";
    }
}
