package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.AlarmLevel;
import com.park.om.common.enums.AlarmSource;
import com.park.om.common.enums.AlarmStatus;
import com.park.om.common.enums.AlarmType;
import com.park.om.common.enums.MetricKey;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.AlarmManualDTO;
import com.park.om.dto.MetricSample;
import com.park.om.entity.AlarmHistory;
import com.park.om.entity.AlarmRule;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.NetworkDevice;
import com.park.om.entity.ParkBuilding;
import com.park.om.mapper.AlarmHistoryMapper;
import com.park.om.mapper.DeviceAlarmMapper;
import com.park.om.mapper.ParkBuildingMapper;
import com.park.om.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 告警状态机：本阶段唯一允许写 device_alarm.status 的入口。
 *
 * 与第五阶段 OrderStateMachine 完全独立；工单状态从不在这里改动。
 * 所有变更用 CAS 条件更新（WHERE id = ? AND status = ? / status &lt; 3），
 * 并发下第二个请求 rows = 0 直接返回明确业务错误，不覆盖他人操作。
 * 同设备+同规则+同轮次用 dedup_key 唯一索引兜底，配合 JVM 内按 key 串行，
 * 保证「并发告警不生成重复记录」；恢复/关闭后 dedup_key 置 NULL，可产生新一轮告警。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmStateMachine {

    private final DeviceAlarmMapper alarmMapper;
    private final AlarmHistoryMapper historyMapper;
    private final ParkBuildingMapper buildingMapper;
    private final NotificationService notificationService;
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public record TriggerResult(DeviceAlarm alarm, boolean created, boolean merged) {}

    /** 规则命中：新建告警，或对未恢复告警合并计数 */
    @Transactional(rollbackFor = Exception.class)
    public TriggerResult trigger(AlarmRule rule, MetricSample sample, String batch) {
        Long deviceId = sample.getDeviceId();
        String lockKey = deviceId + ":" + rule.getId();
        synchronized (locks.computeIfAbsent(lockKey, k -> new Object())) {
            LocalDateTime now = LocalDateTime.now();
            BigDecimal value = sample.valueOf(rule.getMetricKey());
            String metricJson = metricJson(sample);

            LambdaQueryWrapper<DeviceAlarm> activeQuery = new LambdaQueryWrapper<DeviceAlarm>()
                    .eq(DeviceAlarm::getDeviceId, deviceId)
                    .eq(DeviceAlarm::getRuleId, rule.getId())
                    .lt(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                    .orderByDesc(DeviceAlarm::getId)
                    .last("LIMIT 1");
            DeviceAlarm active = alarmMapper.selectOne(activeQuery);
            if (active != null) {
                LambdaUpdateWrapper<DeviceAlarm> merge = new LambdaUpdateWrapper<DeviceAlarm>()
                        .eq(DeviceAlarm::getId, active.getId())
                        .lt(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                        .setSql("alarm_count = alarm_count + 1")
                        .set(DeviceAlarm::getLastTime, now)
                        .set(DeviceAlarm::getLastMetricJson, metricJson)
                        .set(DeviceAlarm::getUpdateTime, now);
                if (alarmMapper.update(null, merge) > 0) {
                    writeHistory(active.getId(), 2, active.getStatus(), active.getStatus(),
                            "MOCK 监控", "重复告警合并：第 " + ((active.getAlarmCount() == null ? 1 : active.getAlarmCount()) + 1)
                                    + " 次命中规则「" + rule.getRuleName() + "」，指标 " + value + unitOf(rule),
                            sample.isMock() ? 1 : 0,
                            batch + "-M" + ((active.getAlarmCount() == null ? 1 : active.getAlarmCount()) + 1));
                    active.setAlarmCount((active.getAlarmCount() == null ? 1 : active.getAlarmCount()) + 1);
                    active.setLastTime(now);
                    log.info("[ALARM] 合并告警 {} 第 {} 次", active.getAlarmNo(), active.getAlarmCount());
                    return new TriggerResult(active, false, true);
                }
            }

            int round = alarmMapper.countByDeviceRule(deviceId, rule.getId()) + 1;
            String dedupKey = deviceId + ":" + rule.getId() + ":" + round;
            DeviceAlarm alarm = new DeviceAlarm();
            alarm.setAlarmNo(generateAlarmNo());
            alarm.setDeviceId(deviceId);
            alarm.setDeviceCode(sample.getDeviceCode());
            alarm.setDeviceName(sample.getDeviceName());
            alarm.setDeviceIp(sample.getDeviceIp());
            alarm.setParkId(1L);
            alarm.setBuildingId(sample.getBuildingId());
            alarm.setBuildingName(sample.getBuildingName() != null ? sample.getBuildingName() : buildingName(sample.getBuildingId()));
            alarm.setAlarmType(rule.getAlarmType());
            alarm.setAlarmLevel(rule.getAlarmLevel());
            alarm.setAlarmTitle(AlarmType.labelOf(rule.getAlarmType()) + " - " + sample.getDeviceName());
            alarm.setAlarmContent(buildContent(rule, sample, value));
            alarm.setAlarmTime(now);
            alarm.setFirstTime(now);
            alarm.setLastTime(now);
            alarm.setStatus(AlarmStatus.UNCONFIRMED.getCode());
            alarm.setAlarmSource(sample.isMock() ? AlarmSource.MOCK.getCode() : AlarmSource.SNMP.getCode());
            alarm.setAlarmCount(1);
            alarm.setRuleId(rule.getId());
            alarm.setRuleName(rule.getRuleName());
            alarm.setMetricKey(rule.getMetricKey());
            alarm.setMetricValue(value);
            alarm.setMetricUnit(unitOf(rule));
            alarm.setIsMock(sample.isMock() ? 1 : 0);
            alarm.setDedupKey(dedupKey);
            alarm.setLastMetricJson(metricJson);
            alarm.setCreateTime(now);
            alarm.setUpdateTime(now);
            try {
                alarmMapper.insert(alarm);
            } catch (DuplicateKeyException e) {
                // 跨 JVM / 并发兜底：唯一索引冲突说明已有人创建，改为合并
                DeviceAlarm exists = alarmMapper.selectByDedupKey(dedupKey);
                log.warn("[ALARM] 并发触发命中唯一键，转为合并 {}", dedupKey);
                if (exists == null) throw e;
                alarmMapper.update(null, new LambdaUpdateWrapper<DeviceAlarm>()
                        .eq(DeviceAlarm::getId, exists.getId())
                        .setSql("alarm_count = alarm_count + 1")
                        .set(DeviceAlarm::getLastTime, now));
                return new TriggerResult(exists, false, true);
            }
            writeHistory(alarm.getId(), 1, null, AlarmStatus.UNCONFIRMED.getCode(),
                    "MOCK 监控", "规则「" + rule.getRuleName() + "」连续 " + rule.getDurationCount()
                            + " 次异常，触发告警，指标 " + value + unitOf(rule),
                    sample.isMock() ? 1 : 0, batch);
            try {
                notificationService.notifyNewAlarm(alarm);
            } catch (Exception e) {
                log.warn("[ALARM] 告警已入库但通知生成失败：{}", e.getMessage());
            }
            log.info("[ALARM] 新告警 {} 设备 {} 规则 {} 轮次 {}",
                    alarm.getAlarmNo(), deviceId, rule.getRuleCode(), round);
            return new TriggerResult(alarm, true, false);
        }
    }

    /** 人工上报告警（来源固定 2，不参与规则合并） */
    @Transactional(rollbackFor = Exception.class)
    public DeviceAlarm manual(AlarmManualDTO dto, NetworkDevice device, LoginUser user) {
        LocalDateTime now = LocalDateTime.now();
        DeviceAlarm alarm = new DeviceAlarm();
        alarm.setAlarmNo(generateAlarmNo());
        alarm.setDeviceId(device.getId());
        alarm.setDeviceCode(device.getDeviceCode());
        alarm.setDeviceName(device.getDeviceName());
        alarm.setDeviceIp(device.getIpAddress());
        alarm.setParkId(1L);
        alarm.setBuildingId(device.getBuildingId());
        alarm.setBuildingName(buildingName(device.getBuildingId()));
        alarm.setAlarmType(dto.getAlarmType());
        alarm.setAlarmLevel(dto.getAlarmLevel());
        alarm.setAlarmTitle(dto.getAlarmTitle().trim());
        alarm.setAlarmContent(dto.getAlarmContent());
        alarm.setAlarmTime(now);
        alarm.setFirstTime(now);
        alarm.setLastTime(now);
        alarm.setStatus(AlarmStatus.UNCONFIRMED.getCode());
        alarm.setAlarmSource(AlarmSource.MANUAL.getCode());
        alarm.setAlarmCount(1);
        alarm.setIsMock(0);
        alarm.setHandlerId(user.getUserId());
        alarm.setHandlerName(user.getRealName());
        alarm.setCreateTime(now);
        alarm.setUpdateTime(now);
        alarmMapper.insert(alarm);
        writeHistory(alarm.getId(), 7, null, AlarmStatus.UNCONFIRMED.getCode(),
                user.getRealName(), "人工上报告警：" + dto.getAlarmTitle(), 0, "MANUAL-" + alarm.getId());
        try { notificationService.notifyNewAlarm(alarm); }
        catch (Exception e) { log.warn("[ALARM] 人工告警通知失败：{}", e.getMessage()); }
        return alarm;
    }

    /** 确认告警：仅未确认 0 → 已确认 1 */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(DeviceAlarm alarm, LoginUser user, String remark) {
        if (alarm.getStatus() == null || alarm.getStatus() != AlarmStatus.UNCONFIRMED.getCode()) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "当前状态为「" + AlarmStatus.labelOf(alarm.getStatus()) + "」，不能确认");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = alarmMapper.update(null, new LambdaUpdateWrapper<DeviceAlarm>()
                .eq(DeviceAlarm::getId, alarm.getId())
                .eq(DeviceAlarm::getStatus, AlarmStatus.UNCONFIRMED.getCode())
                .set(DeviceAlarm::getStatus, AlarmStatus.CONFIRMED.getCode())
                .set(DeviceAlarm::getConfirmUserId, user.getUserId())
                .set(DeviceAlarm::getConfirmUserName, user.getRealName())
                .set(DeviceAlarm::getConfirmTime, now)
                .set(DeviceAlarm::getHandlerId, user.getUserId())
                .set(DeviceAlarm::getHandlerName, user.getRealName())
                .set(DeviceAlarm::getHandleTime, now)
                .set(DeviceAlarm::getUpdateTime, now));
        if (rows == 0) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(), "告警状态已被其他操作变更，请刷新后重试");
        }
        writeHistory(alarm.getId(), 3, AlarmStatus.UNCONFIRMED.getCode(), AlarmStatus.CONFIRMED.getCode(),
                user.getRealName(), "确认告警" + (remark == null || remark.isBlank() ? "" : "：" + remark),
                0, "CONFIRM-" + alarm.getId() + "-" + System.nanoTime());
        alarm.setStatus(AlarmStatus.CONFIRMED.getCode());
        alarm.setConfirmUserId(user.getUserId());
        alarm.setConfirmUserName(user.getRealName());
        alarm.setConfirmTime(now);
    }

    /** 关闭告警：必须填原因；已恢复/已关闭不能再处理 */
    @Transactional(rollbackFor = Exception.class)
    public void close(DeviceAlarm alarm, LoginUser user, String reason) {
        Integer current = alarm.getStatus();
        if (AlarmStatus.isFinal(current)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "告警已处于「" + AlarmStatus.labelOf(current) + "」，不能重复处理");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = alarmMapper.update(null, new LambdaUpdateWrapper<DeviceAlarm>()
                .eq(DeviceAlarm::getId, alarm.getId())
                .lt(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                .set(DeviceAlarm::getStatus, AlarmStatus.CLOSED.getCode())
                .set(DeviceAlarm::getCloseReason, reason)
                .set(DeviceAlarm::getHandleTime, now)
                .set(DeviceAlarm::getHandlerId, user.getUserId())
                .set(DeviceAlarm::getHandlerName, user.getRealName())
                .set(DeviceAlarm::getDedupKey, null)
                .set(DeviceAlarm::getUpdateTime, now));
        if (rows == 0) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(), "告警状态已被其他操作变更，请刷新后重试");
        }
        writeHistory(alarm.getId(), 5, current, AlarmStatus.CLOSED.getCode(),
                user.getRealName(), "关闭告警，原因：" + reason, 0,
                "CLOSE-" + alarm.getId() + "-" + System.nanoTime());
        alarm.setStatus(AlarmStatus.CLOSED.getCode());
        alarm.setCloseReason(reason);
    }

    /** 监控检测到恢复：活跃告警 → 已恢复 3，释放去重键，允许下一轮新告警 */
    @Transactional(rollbackFor = Exception.class)
    public boolean recover(DeviceAlarm alarm, String batch) {
        Integer current = alarm.getStatus();
        if (!AlarmStatus.isActive(current)) return false;
        LocalDateTime now = LocalDateTime.now();
        int rows = alarmMapper.update(null, new LambdaUpdateWrapper<DeviceAlarm>()
                .eq(DeviceAlarm::getId, alarm.getId())
                .lt(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                .set(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                .set(DeviceAlarm::getRecoverTime, now)
                .set(DeviceAlarm::getDedupKey, null)
                .set(DeviceAlarm::getUpdateTime, now));
        if (rows == 0) return false;
        writeHistory(alarm.getId(), 4, current, AlarmStatus.RECOVERED.getCode(),
                "MOCK 监控", "连续正常指标达到恢复条件，告警自动恢复（工单完成不等于设备恢复）",
                1, batch + "-RECOVER-" + alarm.getId());
        alarm.setStatus(AlarmStatus.RECOVERED.getCode());
        alarm.setRecoverTime(now);
        alarm.setDedupKey(null);
        try { notificationService.notifyAlarmRecover(alarm); }
        catch (Exception e) { log.warn("[ALARM] 恢复通知失败：{}", e.getMessage()); }
        log.info("[ALARM] 告警 {} 已恢复，可产生新一轮告警", alarm.getAlarmNo());
        return true;
    }

    /** 查找设备+规则下仍未恢复的告警 */
    public DeviceAlarm findActive(Long deviceId, Long ruleId) {
        return alarmMapper.selectOne(new LambdaQueryWrapper<DeviceAlarm>()
                .eq(DeviceAlarm::getDeviceId, deviceId)
                .eq(DeviceAlarm::getRuleId, ruleId)
                .lt(DeviceAlarm::getStatus, AlarmStatus.RECOVERED.getCode())
                .orderByDesc(DeviceAlarm::getId)
                .last("LIMIT 1"));
    }

    public void writeHistory(Long alarmId, int actionType, Integer oldStatus, Integer newStatus,
                             String operator, String content, int isMock, String bizKey) {
        AlarmHistory h = new AlarmHistory();
        h.setAlarmId(alarmId);
        h.setActionType(actionType);
        h.setOldStatus(oldStatus);
        h.setNewStatus(newStatus);
        h.setOperatorName(operator);
        h.setContent(content == null ? null : (content.length() > 1000 ? content.substring(0, 1000) : content));
        h.setIsMock(isMock);
        h.setBizKey(bizKey == null ? UUID.randomUUID().toString() : bizKey);
        h.setCreateTime(LocalDateTime.now());
        try { historyMapper.insert(h); }
        catch (DuplicateKeyException ignored) { log.debug("[ALARM] 历史记录幂等跳过 {}", bizKey); }
    }

    private String buildContent(AlarmRule rule, MetricSample sample, BigDecimal value) {
        return "【MOCK 模拟监控数据，非真实 SNMP 采集】设备 " + sample.getDeviceName()
                + "（" + sample.getDeviceIp() + "）" + AlarmType.labelOf(rule.getAlarmType())
                + "，规则「" + rule.getRuleName() + "」阈值 " + rule.getThresholdOp()
                + rule.getThresholdValue() + unitOf(rule) + "，实测 " + value + unitOf(rule)
                + "，连续 " + rule.getDurationCount() + " 次异常触发。等级："
                + AlarmLevel.labelOf(rule.getAlarmLevel()) + "。";
    }

    private String unitOf(AlarmRule rule) {
        MetricKey key = MetricKey.of(rule.getMetricKey());
        return key == null ? "" : key.getUnit();
    }

    private String metricJson(MetricSample s) {
        return "{\"cpu\":" + s.getCpuUsage() + ",\"memory\":" + s.getMemoryUsage()
                + ",\"latencyMs\":" + s.getLatencyMs() + ",\"packetLoss\":" + s.getPacketLoss()
                + ",\"temperature\":" + s.getTemperature() + ",\"online\":" + s.getOnlineStatus()
                + ",\"interface\":" + s.getInterfaceStatus() + ",\"source\":\"MOCK\"}";
    }

    private String buildingName(Long buildingId) {
        if (buildingId == null) return null;
        try {
            ParkBuilding b = buildingMapper.selectById(buildingId);
            return b == null ? null : b.getBuildingName();
        } catch (Exception e) { return null; }
    }

    private String generateAlarmNo() {
        return "AL" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }
}
