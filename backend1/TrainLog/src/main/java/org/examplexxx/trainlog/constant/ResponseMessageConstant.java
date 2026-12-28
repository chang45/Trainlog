package org.examplexxx.trainlog.constant;

/** 各业务接口返回的固定成功提示。 */
public final class ResponseMessageConstant {

    private ResponseMessageConstant() {
    }

    // 用户管理
    public static final String USER_STATUS_UPDATED = "已更新用户状态";
    /** 管理员重置密码成功提示。 */
    public static final String USER_PASSWORD_RESET = "密码已重置，用户需重新登录";

    // 动作与视频
    public static final String EXERCISE_ADDED = "动作已添加";
    public static final String EXERCISE_UPDATED = "动作已更新";
    public static final String EXERCISE_DELETED = "动作已删除";
    public static final String VIDEO_SAVED = "视频已保存";

    // 饮食与识别
    public static final String RECOGNITION_RETRIED = "已提交重新识别";
    public static final String DIET_SAVED = "已保存";
    public static final String DIET_UPDATED = "已更新";
    public static final String RECOGNITION_SUBMITTED = "识别任务已提交";
    public static final String IMAGE_UPLOADED = "图片已上传";

    // 训练计划
    public static final String PROGRAM_CREATED = "计划已创建";
    public static final String PROGRAM_UPDATED = "计划已更新";
    public static final String PROGRAM_DELETED = "计划已删除";
    public static final String PROGRAM_ACTIVATED = "已设为当前计划";
    public static final String PROGRAM_ITEM_ADDED = "计划项已添加";
    public static final String PROGRAM_ITEM_UPDATED = "计划项已更新";
    public static final String PROGRAM_ITEM_DELETED = "计划项已删除";

    // 训练记录
    public static final String RECORD_SAVED = "记录已保存";
    public static final String RECORD_UPDATED = "记录已更新";
    public static final String RECORD_DELETED = "记录已删除";
}
