package com.park.om.common.enums;

/** 监控指标键，规则引擎只认这些键，不依赖具体采集实现 */
public enum MetricKey {
    ONLINE("在线状态", ""),
    CPU("CPU 使用率", "%"),
    MEMORY("内存使用率", "%"),
    PACKET_LOSS("丢包率", "%"),
    LATENCY("网络延迟", "ms"),
    TEMPERATURE("设备温度", "℃"),
    INTERFACE("接口状态", ""),
    POWER("电源状态", ""),
    DEVICE("设备状态", "");

    private final String label;
    private final String unit;

    MetricKey(String label, String unit) { this.label = label; this.unit = unit; }
    public String getLabel() { return label; }
    public String getUnit() { return unit; }

    public static MetricKey of(String key) {
        for (MetricKey v : values()) if (v.name().equalsIgnoreCase(key)) return v;
        return null;
    }
}
