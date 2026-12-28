package org.examplexxx.trainlog.enums;

/**
 * 业务错误码：code 与 HTTP 状态码保持一致，message 是给前端的提示。
 * 所有业务异常消息统一在这里管理，避免散落在各处。
 */
public enum ErrorCode {

    // ==================== 通用 ====================
    PLEASE_LOGIN(401, "请先登录"),
    UNAUTHORIZED(401, "未登录或登录已过期，请重新登录"),
    BODY_REQUIRED(400, "请求体不能为空"),
    REQUEST_FORMAT_INVALID(400, "请求格式不正确"),
    PARAM_FORMAT_INVALID(400, "参数 {0} 格式不正确"),
    PARAM_MISSING(400, "缺少必填参数：{0}"),
    VIDEO_URL_INVALID(400, "请输入可直接播放的动画文件地址"),
    VIDEO_UPLOAD_FAILED(502, "教学动画上传失败，请稍后重试"),
    VIDEO_SIGN_FAILED(502, "教学动画暂时不可用，请检查 OSS 配置"),
    METHOD_NOT_SUPPORTED(405, "请求方法不支持"),
    DATA_EXISTS(409, "数据已存在，请勿重复提交"),
    RESOURCE_NOT_FOUND(404, "请求的资源不存在"),
    INTERNAL_ERROR(500, "服务器繁忙，请稍后再试"),
    PARAM_REQUIRED(400, "请选择{0}"),
    FIELD_RANGE(400, "{0}需在 0-500 克之间"),
    FIELD_INVALID(400, "{0}取值不合法"),
    DESCRIPTION_TOO_LONG(400, "描述最多 200 个字符"),
    DATE_FORMAT_INVALID(400, "日期格式不正确"),
    USER_NOT_FOUND(401, "用户不存在"),
    ACCOUNT_NOT_FOUND(401, "账号不存在，请重新登录"),

    // ==================== 认证 / 登录 / 注册 ====================
    USERNAME_REQUIRED(400, "请输入用户名"),
    PASSWORD_REQUIRED(400, "请输入密码"),
    CURRENT_PASSWORD_REQUIRED(400, "请输入当前密码"),
    CURRENT_PASSWORD_INCORRECT(400, "当前密码不正确"),
    NEW_PASSWORD_INVALID(400, "新密码需 8 至 64 位，且包含英文字母和数字"),
    PASSWORD_UNCHANGED(400, "新密码不能与当前密码相同"),
    PASSWORD_CHANGE_LIMITED(429, "修改密码过于频繁，请稍后再试"),
    CAPTCHA_INVALID(400, "验证码错误或已失效，请刷新后重试"),
    LOGIN_FAILED(401, "用户名或密码错误"),
    ACCOUNT_DISABLED(403, "该账号已被禁用"),
    FORBIDDEN(403, "没有操作权限"),
    ADMIN_SELF_OPERATION(400, "不能修改自己的账号权限或启用状态"),
    /** 管理员不能重置自己或其他管理员的密码。 */
    ADMIN_PASSWORD_RESET_FORBIDDEN(403, "只能重置训练者或教练的密码"),
    COACH_RELATION_REQUIRED(403, "教练关系不存在或授权已取消"),
    COACH_INVITATION_INVALID(409, "邀请已处理或已过期"),
    COACH_ALREADY_BOUND(409, "学员已绑定教练"),
    WEEK_TASK_INVALID(400, "周任务与训练记录不匹配"),
    WEEK_TASK_COMPLETED(409, "周任务已经完成"),
    ACCOUNT_LOCKED(423, "登录失败次数过多，账号已临时锁定，请稍后再试"),
    LOGIN_RATE_LIMITED(429, "登录请求过于频繁，请稍后再试"),
    LOGIN_USER_RATE_LIMITED(429, "该账号登录请求过于频繁，请稍后再试"),
    REGISTER_RATE_LIMITED(429, "注册请求过于频繁，请稍后再试"),
    REGISTER_QUOTA_EXCEEDED(429, "注册次数过多，请稍后再试"),
    USERNAME_TOO_LONG(400, "用户名最多 50 个字符"),
    REGISTERING(409, "该用户名正在注册中，请稍后再试"),
    USERNAME_EXISTS(409, "该用户名已被注册"),

    // ==================== 个人资料 / 营养 ====================
    HEIGHT_WEIGHT_REQUIRED(400, "请填写身高和体重"),
    HEIGHT_RANGE(400, "身高需在 50-250 厘米之间"),
    WEIGHT_RANGE(400, "体重需在 20-300 公斤之间"),
    AGE_RANGE(400, "请填写年龄（10-100 岁）"),
    HEIGHT_REQUIRED(400, "请先填写有效身高（50-250 厘米）"),
    WEIGHT_REQUIRED(400, "请先填写有效体重（20-300 公斤）"),
    AGE_REQUIRED(400, "请先填写有效年龄（10-100 岁）"),
    AGE_RANGE_INVALID(400, "年龄需在 10-100 岁之间"),
    GENDER_REQUIRED(400, "请先选择性别"),
    GENDER_INVALID(400, "性别取值不合法"),
    AVATAR_URL_INVALID(400, "头像地址无效，请重新上传"),

    // ==================== 训练记录 ====================
    RECORD_ID_REQUIRED(400, "缺少记录 id"),
    RECORD_NOT_FOUND(404, "记录不存在或不属于你"),
    TITLE_REQUIRED(400, "请填写训练项目"),
    TITLE_TOO_LONG(400, "训练项目最多 80 个字符"),
    TRAINING_DATE_REQUIRED(400, "请选择训练日期"),
    DURATION_TOO_SHORT(400, "训练时长至少 1 分钟"),
    DURATION_TOO_LONG(400, "训练时长不能超过 1440 分钟"),
    INTENSITY_RANGE(400, "主观强度需在 1-10 之间"),
    CALORIES_NEGATIVE(400, "消耗热量不能为负数"),
    NOTES_TOO_LONG(400, "备注最多 500 个字符"),
    UNKNOWN_TRAINING_TYPE(400, "未知的训练类型"),
    CATEGORY_TYPE_MISMATCH(400, "训练大类和具体项目不匹配"),
    STRENGTH_SETS_REQUIRED(400, "力量训练请填写组数"),
    STRENGTH_REPS_REQUIRED(400, "力量训练请填写每组次数"),
    WEIGHT_NEGATIVE(400, "重量不能为负数"),
    DISTANCE_NEGATIVE(400, "距离不能为负数"),
    LOAD_NEGATIVE(400, "负重不能为负数"),

    // ==================== 训练计划 ====================
    PROGRAM_LIMIT(400, "最多创建 {0} 个计划"),
    PROGRAM_NOT_FOUND(404, "计划不存在或不属于你"),
    PROGRAM_ITEM_NOT_FOUND(404, "计划项不存在"),
    ITEM_NOTE_TOO_LONG(400, "备注最多 60 个字符"),
    STAGE_GOAL_INVALID(400, "阶段目标只能是增肌或减脂"),
    PROGRAM_GOAL_INVALID(400, "计划目标只能是增肌、减脂或维持"),
    CATEGORY_REQUIRED(400, "请选择训练大类"),
    UNKNOWN_CATEGORY(400, "未知的训练大类"),
    PROGRAM_ID_REQUIRED(400, "缺少计划 id"),
    PROGRAM_NAME_REQUIRED(400, "请填写计划名"),
    PROGRAM_NAME_TOO_LONG(400, "计划名最多 50 个字符"),
    COACH_PROGRAM_TASK_REQUIRED(400, "请至少添加一项训练安排"),
    COACH_PROGRAM_TASK_LIMIT(400, "一份周计划最多包含 {0} 项训练"),
    COACH_PROGRAM_PAST_WEEK(400, "不能修改已结束周期的计划"),
    COACH_PROGRAM_SELF_WEEK(400, "学员自建计划的修改从本周起生效"),
    COACH_PROGRAM_CHANGED(409, "计划已变更或训练已完成，请刷新后重试"),

    // ==================== 饮食记录 ====================
    DIET_NOT_FOUND(404, "饮食记录不存在或不属于你"),
    FOOD_NAME_REQUIRED(400, "请填写食物名"),
    FOOD_NAME_TOO_LONG(400, "食物名最多 100 个字符"),
    CALORIES_RANGE(400, "热量需在 0-5000 千卡之间"),
    MEAL_TYPE_REQUIRED(400, "请选择餐次"),
    MEAL_TYPE_INVALID(400, "餐次只能是早餐、午餐或晚餐"),

    // ==================== 饮食识别 / AI ====================
    DIET_IMAGE_REQUIRED(400, "请上传饮食图片"),
    IMAGE_FORMAT_INVALID(400, "图片格式不正确"),
    IMAGE_TOO_LARGE(400, "图片太大，请压缩后再试"),
    RECOGNITION_SUBMIT_FAILED(503, "识别任务提交失败，请稍后重试"),
    RECOGNITION_PUBLISH_FAILED(503, "消息发送失败或路由不可达"),
    RECOGNITION_TIMEOUT(504, "识别任务处理超时"),
    RECOGNITION_QUEUE_TIMEOUT(504, "等待消息领取超时"),
    RECOGNITION_WRITE_FAILED(500, "识别结果保存失败"),
    RECOGNITION_INPUT_MISSING(409, "缺少识别原图，请重新提交"),
    RECOGNITION_REPLAY_CONFLICT(409, "任务已处理或缺少原图，请刷新列表"),
    RECOGNITION_STALE(409, "识别任务已由其他批次接管"),
    RECOGNITION_TASK_NOT_FOUND(404, "识别任务不存在"),
    AI_NOT_CONFIGURED(503, "AI 未配置，暂时无法识别"),
    AI_RECOGNITION_FAILED(502, "AI 识别失败，请换一张清晰的图片"),
    AI_RECOGNITION_FAILED_RETRY(502, "AI 识别失败，请稍后重试"),

    // ==================== 好友 / 聊天 ====================
    CANNOT_ADD_SELF(400, "不能添加自己为好友"),
    ALREADY_FRIEND(409, "你们已经是好友了"),
    FRIEND_REQUEST_EXISTS(409, "已发送过好友申请，请等待对方处理"),
    FRIEND_REQUEST_NOT_FOUND(404, "好友申请不存在"),
    NOT_FRIEND(403, "你们还不是好友"),
    FRIEND_USER_NOT_FOUND(404, "用户不存在"),
    CHAT_SELF(400, "不能给自己发消息"),
    CHAT_CONTENT_REQUIRED(400, "消息内容不能为空"),
    CHAT_CONTENT_TOO_LONG(400, "消息内容最多 2000 个字符"),

    // ==================== 限流 ====================
    AI_RATE_LIMITED(429, "AI 请求过于频繁，请稍后再试"),
    AI_GENERATING(409, "已有问题正在生成，请等待完成后再操作"),
    AI_BUSY(503, "AI 服务繁忙，请稍后重试"),
    AI_GENERATION_TIMEOUT(504, "生成超时，请稍后重试"),
    AI_GENERATION_FAILED(502, "生成失败，请稍后重试"),
    RECOGNITION_PENDING_LIMIT(429, "已有多条识别任务正在处理，请等待完成"),
    RECOGNITION_REQUEST_ID_INVALID(400, "识别请求编号格式不正确"),
    CONCURRENT_OPERATION(409, "数据正在被其他请求修改，请刷新后重试"),
    CONCURRENCY_UNAVAILABLE(503, "系统繁忙，请稍后重试"),
    DUPLICATE_SUBMISSION(409, "请求正在处理或已完成，请勿重复提交"),
    REQUEST_ID_INVALID(400, "请求编号格式不正确"),
    PROFILE_VERSION_REQUIRED(400, "缺少资料版本，请刷新后重试"),
    PROFILE_CHANGED(409, "资料已在其他设备更新，请刷新后重新编辑"),
    CHAT_REQUEST_CONFLICT(409, "消息编号已被其他消息使用"),
    CHAT_CURSOR_INVALID(400, "聊天消息游标不正确"),
    CHAT_CONNECTION_EXPIRED(401, "登录已失效，请重新登录"),
    CHAT_FORMAT_INVALID(400, "消息格式不正确"),
    CHAT_CONNECTION_BUSY(503, "聊天连接繁忙，请重新连接");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
