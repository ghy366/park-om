package com.park.om.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 统一采集接口的指标样本。
 * source=1 表示 MOCK 模拟，source=2 才是真实 SNMP（本阶段未实现）。
 */
@Data
public class MetricSample implements Serializable {
    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private String deviceIp;
    private Long buildingId;
    private String buildingName;
    private Integer onlineStatus = 1;
    private BigDecimal cpuUsage;
    private BigDecimal memoryUsage;
    private BigDecimal latencyMs;
    private BigDecimal packetLoss;
    private BigDecimal temperature;
    private Integer interfaceStatus = 1;
    private Integer source = 1;
    private String collectBatch;
    private LocalDateTime collectTime;

    public boolean isMock() { return source == null || source == 1; }

    /** 规则引擎按指标键取值，不依赖采集实现 */
    public BigDecimal valueOf(String metricKey) {
        if (metricKey == null) return null;
        return switch (metricKey.toUpperCase()) {
            case "ONLINE" -> BigDecimal.valueOf(onlineStatus == null ? 1 : onlineStatus);
            case "CPU" -> cpuUsage;
            case "MEMORY" -> memoryUsage;
            case "PACKET_LOSS" -> packetLoss;
            case "LATENCY" -> latencyMs;
            case "TEMPERATURE" -> temperature;
            case "INTERFACE" -> BigDecimal.valueOf(interfaceStatus == null ? 1 : interfaceStatus);
            default -> null;
        };
    }
}
