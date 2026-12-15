package com.park.om.service;

import com.park.om.dto.MetricSample;
import com.park.om.entity.NetworkDevice;
import com.park.om.mapper.NetworkDeviceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 模拟监控采集器（MOCK）。
 *
 * 设计要点：
 * 1) 每个设备的状态保存在内存 SimState 中，按采集周期推进，不在每次请求时随机翻转，
 *    异常会持续若干周期后再恢复，满足「异常状态必须具有一定持续时间」。
 * 2) 只有约 15% 的设备被选为易异常设备（按设备 ID 确定性选取，不随机），大部分设备正常。
 * 3) 指标用基于 tick 的正弦波动 + 固定基线，数值合理且可复现。
 * 4) 所有样本 source=1(MOCK)，落库 device_metric.source=1，UI 明确标注 MOCK，
 *    绝不描述成真实 SNMP 采集结果。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MockMetricCollector implements DeviceMetricCollector {

    private final NetworkDeviceMapper deviceMapper;
    private final Map<Long, SimState> states = new ConcurrentHashMap<>();
    private final AtomicLong tick = new AtomicLong();

    private static final String[] ANOMALY_KEYS = {"CPU", "PACKET_LOSS", "LATENCY", "TEMPERATURE", "ONLINE"};

    @Override
    public String source() { return "MOCK"; }

    @Override
    public boolean isMock() { return true; }

    @Override
    public List<MetricSample> collect(List<NetworkDevice> devices, String batch) {
        long t = tick.incrementAndGet();
        LocalDateTime now = LocalDateTime.now();
        List<MetricSample> result = new ArrayList<>();
        for (NetworkDevice d : devices) {
            try {
                SimState st = states.computeIfAbsent(d.getId(), SimState::new);
                st.advance(t);
                result.add(build(st, d, t, batch, now));
            } catch (Exception e) {
                log.warn("[MOCK] 设备 {} 指标生成失败，跳过：{}", d.getId(), e.getMessage());
            }
        }
        return result;
    }

    @Override
    public MetricSample force(Long deviceId, String metricKey, BigDecimal value, String batch) {
        NetworkDevice d = deviceMapper.selectById(deviceId);
        if (d == null) {
            throw new IllegalArgumentException("设备不存在: " + deviceId);
        }
        MetricSample s = build(new SimState(deviceId), d, tick.incrementAndGet(), batch, LocalDateTime.now());
        if (metricKey != null && value != null) {
            applyOverride(s, metricKey.toUpperCase(), value);
        }
        s.setCollectBatch(batch);
        return s;
    }

    private MetricSample build(SimState st, NetworkDevice d, long t, String batch, LocalDateTime now) {
        MetricSample s = new MetricSample();
        s.setDeviceId(d.getId());
        s.setDeviceCode(d.getDeviceCode());
        s.setDeviceName(d.getDeviceName());
        s.setDeviceIp(d.getIpAddress());
        s.setBuildingId(d.getBuildingId());
        s.setSource(1);
        s.setCollectBatch(batch);
        s.setCollectTime(now);
        double wave = Math.sin((t + d.getId()) * 0.73) * 3.0;
        s.setCpuUsage(bd(35 + wave));
        s.setMemoryUsage(bd(48 + wave * 0.8));
        s.setLatencyMs(bd(28 + wave * 1.6));
        s.setPacketLoss(bd(0.4 + Math.abs(wave) * 0.12));
        s.setTemperature(bd(42 + wave * 0.5));
        s.setOnlineStatus(1);
        s.setInterfaceStatus(1);
        if (st.isAnomaly()) {
            String key = st.getAnomalyKey();
            switch (key) {
                case "CPU" -> s.setCpuUsage(bd(92 + wave));
                case "PACKET_LOSS" -> s.setPacketLoss(bd(16 + Math.abs(wave)));
                case "LATENCY" -> s.setLatencyMs(bd(280 + wave * 3));
                case "TEMPERATURE" -> s.setTemperature(bd(72 + wave));
                case "ONLINE" -> { s.setOnlineStatus(0); s.setInterfaceStatus(0); }
                case "MEMORY" -> s.setMemoryUsage(bd(95 + wave));
                default -> { }
            }
        }
        return s;
    }

    private void applyOverride(MetricSample s, String key, BigDecimal v) {
        switch (key) {
            case "ONLINE" -> { s.setOnlineStatus(v.intValue() == 0 ? 0 : 1); if (v.intValue() == 0) s.setInterfaceStatus(0); }
            case "CPU" -> s.setCpuUsage(v);
            case "MEMORY" -> s.setMemoryUsage(v);
            case "PACKET_LOSS" -> s.setPacketLoss(v);
            case "LATENCY" -> s.setLatencyMs(v);
            case "TEMPERATURE" -> s.setTemperature(v);
            case "INTERFACE" -> s.setInterfaceStatus(v.intValue() == 0 ? 0 : 1);
            default -> throw new IllegalArgumentException("不支持的监控指标: " + key);
        }
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    /** 单设备模拟状态：正常/异常相位交替，每相位持续固定周期 */
    private static class SimState {
        private final long deviceId;
        private final boolean prone;
        private final String anomalyKey;
        private boolean anomaly = false;
        private int remaining;

        SimState(long deviceId) {
            this.deviceId = deviceId;
            this.prone = (deviceId * 37 % 100) < 15;
            this.anomalyKey = ANOMALY_KEYS[(int) (deviceId % ANOMALY_KEYS.length)];
            this.remaining = 8 + (int) (deviceId % 5);
        }

        synchronized void advance(long t) {
            if (--remaining > 0) return;
            if (anomaly) {
                anomaly = false;
                remaining = 8 + (int) (t % 5);
            } else if (prone) {
                anomaly = true;
                remaining = 5 + (int) (t % 3);
            } else {
                remaining = 8 + (int) (t % 5);
            }
        }

        boolean isAnomaly() { return anomaly; }
        String getAnomalyKey() { return anomalyKey; }
    }
}
