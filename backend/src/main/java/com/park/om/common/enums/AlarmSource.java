package com.park.om.common.enums;

/** 告警来源：1模拟监控(MOCK) 2人工上报 3SNMP采集(预留，未接入) */
public enum AlarmSource {
    MOCK(1, "模拟监控 MOCK"),
    MANUAL(2, "人工上报"),
    SNMP(3, "SNMP 采集（预留未接入）");

    private final int code;
    private final String label;

    AlarmSource(int code, String label) { this.code = code; this.label = label; }
    public int getCode() { return code; }
    public String getLabel() { return label; }

    public static String labelOf(Integer code) {
        for (AlarmSource v : values()) {
            if (v.code == (code == null ? -1 : code)) return v.label;
        }
        return "未知";
    }
}
