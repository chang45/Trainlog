package org.examplexxx.trainlog.enums;

/**
 * 好友关系状态。
 */
public enum FriendStatus {

    /** 待处理 */
    PENDING("待处理"),

    /** 已通过 */
    ACCEPTED("已通过"),

    /** 已拒绝 */
    REJECTED("已拒绝");

    private final String label;

    FriendStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
