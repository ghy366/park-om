package com.park.om.service;

import com.park.om.dto.MetricSample;
import com.park.om.entity.NetworkDevice;

import java.math.BigDecimal;
import java.util.List;

/**
 * 统一设备指标采集接口。
 * 规则引擎只依赖本接口，不依赖 MOCK 实现；后续接入 SNMP 时新增实现即可，
 * 不需要改动规则引擎与告警状态机。
 *
 * 当前实现：MockMetricCollector（source=MOCK，模拟数据，非真实采集）
 * 预留实现：SnmpMetricCollector（本阶段为空实现，未接入真实设备）
 */
public interface DeviceMetricCollector {

    /** 采集器标识：MOCK / SNMP */
    String source();

    /** 是否为模拟数据（前端必须显式标注 MOCK） */
    boolean isMock();

    /** 采集一批设备的指标 */
    List<MetricSample> collect(List<NetworkDevice> devices, String batch);

    /**
     * 测试专用：构造单设备确定性样本（仅 MOCK 实现），用于验证规则引擎。
     * 真实 SNMP 实现不应支持人为注入指标。
     */
    default MetricSample force(Long deviceId, String metricKey, BigDecimal value, String batch) {
        throw new UnsupportedOperationException(source() + " 采集器不支持人为注入指标");
    }
}
