package com.park.om.common.enums;

/** 告警状态：0未确认 1已确认 2处理中 3已恢复 4已关闭 */
public enum AlarmStatus {
    UNCONFIRMED(0, "未确认"),
    CONFIRMED(1, "已确认"),
    PROCESSING(2, "处理中"),
    RECOVERED(3, "已恢复"),
    CLOSED(4, "已关闭");

    private final int code;
    private final String label;

    AlarmStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() { return code; }
    public String getLabel() { return label; }

    public static String labelOf(Integer code) {
        for (AlarmStatus v : values()) {
            if (v.code == (code == null ? -1 : code)) return v.label;
        }
        return "未知";
    }

    /** 已恢复/已关闭是终态，不能再被标记为处理中或重复确认 */
    public static boolean isFinal(Integer code) {
        return code != null && (code == RECOVERED.code || code == CLOSED.code);
    }

    /** 是否属于「活跃告警」（参与重复合并） */
    public static boolean isActive(Integer code) {
        return code != null && code < RECOVERED.code;
    }
}
