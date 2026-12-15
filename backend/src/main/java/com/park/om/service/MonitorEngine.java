package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.config.websocket.NotificationWebSocketHandler;
import com.park.om.dto.MetricSample;
import com.park.om.dto.TestTriggerDTO;
import com.park.om.entity.AlarmRule;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.DeviceMetric;
import com.park.om.entity.NetworkDevice;
import com.park.om.mapper.DeviceMetricMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.SysConfigMapper;
import com.park.om.vo.MonitorRunVO;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 模拟监控引擎 + 统一规则执行器。
 *
 * 规则引擎只依赖 DeviceMetricCollector 接口和 AlarmRule 实体，
 * 不依赖 MOCK 具体实现；替换成 SnmpMetricCollector 无需改动本类的判定逻辑。
 *
 * 线程安全：
 * - running(AtomicBoolean) 防止定时任务重入；
 * - 每个 deviceId:ruleId 一个 Counter 并 synchronized，连续异常/正常次数不会串；
 * - 告警创建/合并由 AlarmStateMachine 的按 key 锁 + dedup_key 唯一索引双重保证。
 * - 单条规则执行失败只记日志并 failed++，绝不中断整个检测批次。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorEngine {

    private final NetworkDeviceMapper deviceMapper;
    private final DeviceMetricMapper metricMapper;
    private final AlarmRuleService ruleService;
    private final AlarmStateMachine stateMachine;
    private final List<DeviceMetricCollector> collectors;
    /** 仅测试触发通道使用；规则判定本体不依赖它 */
    private final MockMetricCollector mockCollector;
    private final SysConfigMapper configMapper;
    private final NotificationWebSocketHandler wsHandler;

    @Value("${alarm.mock.enabled:true}")
    private boolean configEnabled = true;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private volatile String lastRun = "尚未执行";

    @PostConstruct
    public void start() {
        log.info("[MONITOR] 模拟监控引擎启动：collector={}，规则数={}，MOCK 数据，非真实 SNMP 采集",
                pickCollector().source(), ruleService.getEnabled().size());
    }

    @PreDestroy
    public void stop() {
        log.info("[MONITOR] 模拟监控引擎停止，最后一次执行：{}", lastRun);
    }

    /** 定时检测；开关优先读 sys_config，回落 application.yml */
    @Scheduled(fixedDelayString = "${alarm.mock.interval-ms:60000}", initialDelay = 30000)
    public void scheduledRun() {
        if (!isEnabled()) {
            log.debug("[MONITOR] 模拟监控开关已关闭，跳过本轮");
            return;
        }
        try {
            MonitorRunVO vo = runOnce();
            log.info("[MONITOR] 本轮完成 batch={} 设备={} 触发={} 合并={} 恢复={} 失败={}",
                    vo.getBatch(), vo.getDeviceCount(), vo.getTriggered(), vo.getMerged(),
                    vo.getRecovered(), vo.getFailed());
        } catch (Exception e) {
            log.error("[MONITOR] 本轮检测异常（不影响下一轮）：{}", e.getMessage(), e);
        }
    }

    public boolean isEnabled() {
        try {
            String v = configMapper.value("alarm.mock.enabled");
            if (v != null) return Boolean.parseBoolean(v.trim());
        } catch (Exception e) {
            log.debug("[MONITOR] 读取 sys_config 开关失败，使用本地配置：{}", e.getMessage());
        }
        return configEnabled;
    }

    /** 手动触发一次全量检测（管理员接口复用） */
    public MonitorRunVO runOnce() {
        if (!running.compareAndSet(false, true)) {
            MonitorRunVO busy = new MonitorRunVO();
            busy.setBatch("SKIPPED");
            busy.getLogs().add("上一轮检测尚未结束，本次跳过，避免重复生成告警");
            return busy;
        }
        MonitorRunVO vo = new MonitorRunVO();
        String batch = "MOCK-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        vo.setBatch(batch);
        vo.setRunTime(LocalDateTime.now().toString());
        try {
            DeviceMetricCollector collector = pickCollector();
            vo.setCollector(collector.source());
            vo.setMock(collector.isMock());
            List<NetworkDevice> devices = deviceMapper.selectList(new LambdaQueryWrapper<NetworkDevice>()
                    .eq(NetworkDevice::getDeleted, 0));
            vo.setDeviceCount(devices.size());
            List<MetricSample> samples;
            try {
                samples = collector.collect(devices, batch);
            } catch (Exception e) {
                // SNMP 未实现等异常：明确记录并回落到 MOCK，不中断监控任务
                vo.setFailed(vo.getFailed() + 1);
                vo.getLogs().add("采集器 " + collector.source() + " 失败：" + e.getMessage() + "，回落 MOCK");
                collector = mockCollector;
                vo.setCollector("MOCK(FALLBACK)");
                samples = collector.collect(devices, batch);
            }
            saveMetrics(samples);
            List<AlarmRule> rules = ruleService.getEnabled();
            vo.setRuleCount(rules.size());
            for (int i = 0; i < samples.size(); i++) {
                evaluateSample(samples.get(i), rules, vo, batch + "-" + i);
            }
            lastRun = batch;
            return vo;
        } catch (Exception e) {
            vo.setFailed(vo.getFailed() + 1);
            vo.getLogs().add("监控批次异常：" + e.getMessage());
            log.error("[MONITOR] 批次 {} 异常：{}", batch, e.getMessage(), e);
            return vo;
        } finally {
            running.set(false);
        }
    }

    /**
     * 管理员测试触发：确定性 MOCK 指标，连续 cycles 次送入规则引擎。
     * recover=true 时再注入正常指标验证恢复；数据全部标记 MOCK。
     */
    public MonitorRunVO runDeterministic(TestTriggerDTO dto) {
        List<AlarmRule> rules = dto.getRuleId() != null
                ? List.of(ruleService.require(dto.getRuleId()))
                : new ArrayList<>(ruleService.getEnabled());
        // 停用规则即使被测试接口显式指定也不执行
        rules = rules.stream().filter(r -> r.getEnabled() != null && r.getEnabled() == 1).toList();
        if (rules.isEmpty()) {
            MonitorRunVO empty = new MonitorRunVO();
            empty.getLogs().add("没有启用的告警规则");
            return empty;
        }
        AlarmRule primary = rules.get(0);
        String metricKey = primary.getMetricKey();
        BigDecimal abnormalValue = dto.getValue() != null ? dto.getValue() : abnormalValue(primary);
        String batch = "TEST-" + (dto.getBizKey() == null || dto.getBizKey().isBlank()
                ? UUID.randomUUID().toString().substring(0, 8) : dto.getBizKey());
        MonitorRunVO vo = new MonitorRunVO();
        vo.setBatch(batch);
        vo.setCollector("MOCK");
        vo.setMock(true);
        vo.setDeviceCount(1);
        vo.setRuleCount(rules.size());
        vo.setRunTime(LocalDateTime.now().toString());
        int cycles = dto.getCycles() == null ? 3 : dto.getCycles();
        for (int i = 1; i <= cycles; i++) {
            MetricSample s = mockCollector.force(dto.getDeviceId(), metricKey, abnormalValue, batch + "-A" + i);
            saveMetrics(List.of(s));
            evaluateSample(s, rules, vo, batch + "-A" + i);
        }
        if (Boolean.TRUE.equals(dto.getRecover())) {
            BigDecimal normalValue = normalValue(metricKey);
            int recoverCycles = Math.max(2, primary.getRecoverCount() == null ? 2 : primary.getRecoverCount());
            for (int i = 1; i <= recoverCycles; i++) {
                MetricSample s = mockCollector.force(dto.getDeviceId(), metricKey, normalValue, batch + "-R" + i);
                saveMetrics(List.of(s));
                evaluateSample(s, rules, vo, batch + "-R" + i);
            }
        }
        log.info("[MONITOR] 测试触发 batch={} device={} rule={} cycles={} recover={} 触发={} 合并={} 恢复={}",
                batch, dto.getDeviceId(), primary.getRuleCode(), cycles, dto.getRecover(),
                vo.getTriggered(), vo.getMerged(), vo.getRecovered());
        return vo;
    }

    /** 核心规则判定：与采集实现无关 */
    private void evaluateSample(MetricSample sample, List<AlarmRule> rules, MonitorRunVO vo, String batch) {
        for (AlarmRule rule : rules) {
            try {
                if (!scopeMatch(rule, sample)) continue;
                BigDecimal value = sample.valueOf(rule.getMetricKey());
                if (value == null) continue;
                boolean abnormal = compare(value, rule);
                String key = sample.getDeviceId() + ":" + rule.getId();
                Counter counter = counters.computeIfAbsent(key, k -> new Counter());
                synchronized (counter) {
                    if (abnormal) { counter.abnormal++; counter.normal = 0; }
                    else { counter.normal++; counter.abnormal = 0; }

                    int duration = rule.getDurationCount() == null ? 3 : rule.getDurationCount();
                    if (counter.abnormal >= duration) {
                        AlarmStateMachine.TriggerResult r = stateMachine.trigger(rule, sample, batch);
                        if (r.created()) vo.setTriggered(vo.getTriggered() + 1);
                        if (r.merged()) vo.setMerged(vo.getMerged() + 1);
                        counter.abnormal = 0;
                    }
                    int recoverCount = rule.getRecoverCount() == null ? 2 : rule.getRecoverCount();
                    if (counter.normal >= recoverCount) {
                        DeviceAlarm active = stateMachine.findActive(sample.getDeviceId(), rule.getId());
                        if (active != null && stateMachine.recover(active, batch)) {
                            vo.setRecovered(vo.getRecovered() + 1);
                        }
                        counter.normal = 0;
                    }
                }
            } catch (Exception e) {
                // 单条规则失败不能导致整个监控任务停止
                vo.setFailed(vo.getFailed() + 1);
                vo.getLogs().add("规则 " + rule.getRuleCode() + " 执行失败：" + e.getMessage());
                log.warn("[MONITOR] 规则 {} 在设备 {} 执行失败：{}",
                        rule.getRuleCode(), sample.getDeviceId(), e.getMessage());
            }
        }
    }

    private boolean scopeMatch(AlarmRule rule, MetricSample sample) {
        Integer scope = rule.getMonitorScope() == null ? 1 : rule.getMonitorScope();
        if (scope == 1) return true;
        String ids = rule.getScopeIds();
        if (ids == null || ids.isBlank()) return false;
        String target = String.valueOf(scope == 2 ? sample.getDeviceId() : sample.getBuildingId());
        for (String part : ids.split(",")) {
            if (part.trim().equals(target)) return true;
        }
        return false;
    }

    private boolean compare(BigDecimal value, AlarmRule rule) {
        BigDecimal threshold = rule.getThresholdValue();
        if (threshold == null) return false;
        int cmp = value.compareTo(threshold);
        return switch (rule.getThresholdOp() == null ? ">=" : rule.getThresholdOp()) {
            case ">" -> cmp > 0;
            case "<" -> cmp < 0;
            case "<=" -> cmp <= 0;
            case "=" -> cmp == 0;
            default -> cmp >= 0;
        };
    }

    private BigDecimal abnormalValue(AlarmRule rule) {
        BigDecimal t = rule.getThresholdValue() == null ? BigDecimal.valueOf(85) : rule.getThresholdValue();
        return switch (rule.getMetricKey().toUpperCase()) {
            case "ONLINE" -> BigDecimal.ZERO;
            case "INTERFACE" -> BigDecimal.ZERO;
            case "LATENCY" -> t.add(BigDecimal.valueOf(100));
            case "PACKET_LOSS" -> t.add(BigDecimal.TEN);
            default -> t.add(BigDecimal.valueOf(20));
        };
    }

    private BigDecimal normalValue(String metricKey) {
        return switch (metricKey.toUpperCase()) {
            case "ONLINE", "INTERFACE" -> BigDecimal.ONE;
            case "LATENCY" -> BigDecimal.valueOf(20);
            case "PACKET_LOSS" -> BigDecimal.ZERO;
            case "TEMPERATURE" -> BigDecimal.valueOf(40);
            case "MEMORY" -> BigDecimal.valueOf(40);
            default -> BigDecimal.valueOf(30);
        };
    }

    private void saveMetrics(List<MetricSample> samples) {
        for (MetricSample s : samples) {
            try {
                DeviceMetric m = new DeviceMetric();
                m.setDeviceId(s.getDeviceId());
                m.setDeviceCode(s.getDeviceCode());
                m.setOnlineStatus(s.getOnlineStatus());
                m.setCpuUsage(clamp(s.getCpuUsage()));
                m.setMemoryUsage(clamp(s.getMemoryUsage()));
                m.setLatencyMs(clamp(s.getLatencyMs()));
                m.setPacketLoss(clamp(s.getPacketLoss()));
                m.setTemperature(clamp(s.getTemperature()));
                m.setInterfaceStatus(s.getInterfaceStatus());
                m.setSource(s.getSource());
                m.setCollectBatch(s.getCollectBatch());
                m.setCollectTime(s.getCollectTime() == null ? LocalDateTime.now() : s.getCollectTime());
                m.setCreateTime(LocalDateTime.now());
                metricMapper.insert(m);
            } catch (Exception e) {
                log.warn("[MONITOR] 指标落库失败 设备 {}：{}", s.getDeviceId(), e.getMessage());
            }
        }
    }

    /** decimal(5,2)/decimal(10,2) 保护：测试注入的极端值截断到合法区间，不让单条指标拖垮整批落库 */
    private BigDecimal clamp(BigDecimal v) {
        if (v == null) return null;
        if (v.compareTo(BigDecimal.ZERO) < 0) return BigDecimal.ZERO;
        if (v.compareTo(BigDecimal.valueOf(999.99)) > 0) return BigDecimal.valueOf(999.99);
        return v;
    }

    private DeviceMetricCollector pickCollector() {
        // 优先真实采集器；本阶段 SNMP 未实现，默认命中 MOCK
        for (DeviceMetricCollector c : collectors) {
            if (!c.isMock()) return c;
        }
        return mockCollector;
    }

    /** 运行时开关（写 sys_config，立即生效，不需要重启） */
    public boolean setEnabled(boolean enabled) {
        configMapper.setMockEnabled(String.valueOf(enabled));
        log.info("[MONITOR] 模拟监控开关已{}（MOCK）", enabled ? "开启" : "关闭");
        return enabled;
    }

    public Map<String, Object> status() {
        return Map.of(
                "enabled", isEnabled(),
                "running", running.get(),
                "collector", pickCollector().source(),
                "mock", true,
                "snmpConnected", false,
                "lastRun", lastRun,
                "onlineUsers", wsHandler.onlineUserCount(),
                "rules", ruleService.getEnabled().size(),
                "note", "当前为 MOCK 模拟监控，未接入真实 SNMP 设备");
    }

    private static class Counter {
        int abnormal = 0;
        int normal = 0;
    }
}
