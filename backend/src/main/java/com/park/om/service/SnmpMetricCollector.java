package com.park.om.service;

import com.park.om.dto.MetricSample;
import com.park.om.entity.NetworkDevice;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 真实 SNMP 采集器 —— 本阶段仅保留扩展点，未实现、未接入任何真实设备。
 *
 * 只有显式打开 alarm.snmp.enabled=true 才会注册；即便注册，collect 也会明确抛出
 * UnsupportedOperationException，绝不返回伪装成真实数据的模拟值。
 * 后续接入时：实现 collect()，把 source 设为 2，规则引擎与前端无需改动。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "alarm.snmp.enabled", havingValue = "true")
public class SnmpMetricCollector implements DeviceMetricCollector {

    public SnmpMetricCollector() {
        log.warn("[SNMP] 采集器已注册但尚未实现真实 SNMP 接入，本阶段所有告警数据均为 MOCK");
    }

    @Override
    public String source() { return "SNMP"; }

    @Override
    public boolean isMock() { return false; }

    @Override
    public List<MetricSample> collect(List<NetworkDevice> devices, String batch) {
        throw new UnsupportedOperationException("真实 SNMP 采集尚未接入，本阶段使用 MOCK 模拟监控数据");
    }
}
