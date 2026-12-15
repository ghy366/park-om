package com.park.om.common.enums;

/** 告警类型：与 device_alarm.alarm_type 一致 */
public enum AlarmType {
    OFFLINE(1, "设备离线", "ONLINE"),
    CPU(2, "CPU 使用率过高", "CPU"),
    MEMORY(3, "内存使用率过高", "MEMORY"),
    INTERFACE(4, "网络接口异常", "INTERFACE"),
    PACKET_LOSS(5, "网络丢包率过高", "PACKET_LOSS"),
    LATENCY(6, "网络延迟过高", "LATENCY"),
    TEMPERATURE(7, "设备温度过高", "TEMPERATURE"),
    POWER(8, "电源异常", "POWER"),
    DEVICE_FAULT(9, "设备故障", "DEVICE");

    private final int code;
    private final String label;
    private final String defaultMetric;

    AlarmType(int code, String label, String defaultMetric) {
        this.code = code; this.label = label; this.defaultMetric = defaultMetric;
    }
    public int getCode() { return code; }
    public String getLabel() { return label; }
    public String getDefaultMetric() { return defaultMetric; }

    public static String labelOf(Integer code) {
        for (AlarmType v : values()) {
            if (v.code == (code == null ? -1 : code)) return v.label;
        }
        return "未知";
    }
}
