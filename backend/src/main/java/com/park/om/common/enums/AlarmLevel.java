package com.park.om.common.enums;

import lombok.Getter;

/** 告警等级：数值与 device_alarm.alarm_level 一致 */
@Getter
public enum AlarmLevel {
    URGENT(1, "紧急", "danger"),
    SERIOUS(2, "严重", "warning"),
    WARN(3, "警告", "primary"),
    INFO(4, "提示", "info");

    private final int code;
    private final String label;
    private final String tone;

    AlarmLevel(int code, String label, String tone) {
        this.code = code;
        this.label = label;
        this.tone = tone;
    }

    public static String labelOf(Integer code) {
        for (AlarmLevel v : values()) {
            if (v.code == (code == null ? -1 : code)) return v.label;
        }
        return "未知";
    }

    public static String toneOf(Integer code) {
        for (AlarmLevel v : values()) {
            if (v.code == (code == null ? -1 : code)) return v.tone;
        }
        return "info";
    }
}
