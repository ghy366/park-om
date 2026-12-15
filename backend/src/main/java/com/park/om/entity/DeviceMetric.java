package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 设备监控指标记录：source=1 表示 MOCK 模拟，绝不是真实 SNMP 采集 */
@Data
@TableName("device_metric")
public class DeviceMetric implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private String deviceCode;
    private Integer onlineStatus;
    private BigDecimal cpuUsage;
    private BigDecimal memoryUsage;
    private BigDecimal latencyMs;
    private BigDecimal packetLoss;
    private BigDecimal temperature;
    private Integer interfaceStatus;
    /** 1 MOCK 模拟 2 SNMP 真实（预留未实现） */
    private Integer source;
    private String collectBatch;
    private LocalDateTime collectTime;
    private LocalDateTime createTime;
}
