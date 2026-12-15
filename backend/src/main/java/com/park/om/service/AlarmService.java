package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.AlarmLevel;
import com.park.om.common.enums.AlarmSource;
import com.park.om.common.enums.AlarmStatus;
import com.park.om.common.enums.AlarmType;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.AlarmCloseDTO;
import com.park.om.dto.AlarmConfirmDTO;
import com.park.om.dto.AlarmManualDTO;
import com.park.om.dto.AlarmQueryDTO;
import com.park.om.entity.AlarmHistory;
import com.park.om.entity.AlarmRule;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.NetworkDevice;
import com.park.om.mapper.AlarmHistoryMapper;
import com.park.om.mapper.AlarmRuleMapper;
import com.park.om.mapper.DeviceAlarmMapper;
import com.park.om.mapper.DeviceMetricMapper;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.security.LoginUser;
import com.park.om.vo.AlarmDetailVO;
import com.park.om.vo.AlarmHistoryVO;
import com.park.om.vo.AlarmStatsVO;
import com.park.om.vo.AlarmVO;
import com.park.om.vo.ChartItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 告警查询、统计与状态操作（写状态一律委托 AlarmStateMachine） */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {

    private final DeviceAlarmMapper alarmMapper;
    private final AlarmHistoryMapper historyMapper;
    private final DeviceMetricMapper metricMapper;
    private final AlarmRuleMapper ruleMapper;
    private final NetworkDeviceMapper deviceMapper;
    private final MaintenanceOrderMapper orderMapper;
    private final AlarmStateMachine stateMachine;
    private final AlarmScopeService scopeService;

    private static final Set<String> SORT_COLUMNS = Set.of("first_time", "last_time", "alarm_level", "alarm_count", "id");

    public PageResult<AlarmVO> page(AlarmQueryDTO dto, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        long pageNo = dto.getPage() == null || dto.getPage() < 1 ? 1 : dto.getPage();
        long size = dto.getSize() == null || dto.getSize() < 1 || dto.getSize() > 100 ? 10 : dto.getSize();
        LambdaQueryWrapper<DeviceAlarm> q = new LambdaQueryWrapper<>();
        scopeService.apply(q, user);
        if (dto.getLevel() != null) q.eq(DeviceAlarm::getAlarmLevel, dto.getLevel());
        if (dto.getStatus() != null) q.eq(DeviceAlarm::getStatus, dto.getStatus());
        if (dto.getDeviceId() != null) q.eq(DeviceAlarm::getDeviceId, dto.getDeviceId());
        if (dto.getBuildingId() != null) q.eq(DeviceAlarm::getBuildingId, dto.getBuildingId());
        if (dto.getAlarmType() != null) q.eq(DeviceAlarm::getAlarmType, dto.getAlarmType());
        if (dto.getAlarmSource() != null) q.eq(DeviceAlarm::getAlarmSource, dto.getAlarmSource());
        if (dto.getIsMock() != null) q.eq(DeviceAlarm::getIsMock, dto.getIsMock());
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            q.and(w -> w.like(DeviceAlarm::getAlarmNo, kw)
                    .or().like(DeviceAlarm::getAlarmTitle, kw)
                    .or().like(DeviceAlarm::getDeviceName, kw)
                    .or().like(DeviceAlarm::getDeviceIp, kw));
        }
        LocalDateTime start = parseTime(dto.getStartDate(), false);
        LocalDateTime end = parseTime(dto.getEndDate(), true);
        if (start != null) q.ge(DeviceAlarm::getFirstTime, start);
        if (end != null) q.le(DeviceAlarm::getFirstTime, end);
        String orderBy = dto.getOrderBy() == null ? "first_time" : dto.getOrderBy();
        if (!SORT_COLUMNS.contains(orderBy)) orderBy = "first_time";
        boolean asc = "asc".equalsIgnoreCase(dto.getSortOrder());
        // 排序字段来自白名单，直接拼列名，不接受任何前端原始字符串
        q.last("ORDER BY " + orderBy + (asc ? " ASC" : " DESC") + ", id DESC");
        IPage<DeviceAlarm> p = alarmMapper.selectPage(new Page<>(pageNo, size), q);
        return PageResult.of(p, toVOList(p.getRecords()));
    }

    public List<AlarmVO> unconfirmed(LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        LambdaQueryWrapper<DeviceAlarm> q = new LambdaQueryWrapper<>();
        scopeService.apply(q, user);
        q.eq(DeviceAlarm::getStatus, AlarmStatus.UNCONFIRMED.getCode())
                .orderByAsc(DeviceAlarm::getAlarmLevel)
                .orderByDesc(DeviceAlarm::getFirstTime)
                .last("LIMIT 20");
        return toVOList(alarmMapper.selectList(q));
    }

    public AlarmDetailVO detail(Long id, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        DeviceAlarm alarm = require(id);
        scopeService.assertCanView(alarm, user);
        AlarmDetailVO vo = new AlarmDetailVO();
        BeanUtils.copyProperties(toVO(alarm), vo);
        List<AlarmHistoryVO> histories = historyMapper.selectByAlarm(id).stream().map(h -> {
            AlarmHistoryVO hvo = new AlarmHistoryVO();
            BeanUtils.copyProperties(h, hvo);
            hvo.setActionLabel(actionLabel(h.getActionType()));
            return hvo;
        }).toList();
        vo.setHistories(histories);
        vo.setMetrics(metricMapper.selectRecentByDevice(alarm.getDeviceId(), 10));
        if (alarm.getRuleId() != null) {
            AlarmRule r = ruleMapper.selectById(alarm.getRuleId());
            if (r != null) {
                Map<String, Object> rm = new LinkedHashMap<>();
                rm.put("id", r.getId());
                rm.put("ruleName", r.getRuleName());
                rm.put("ruleCode", r.getRuleCode());
                rm.put("metricKey", r.getMetricKey());
                rm.put("thresholdValue", r.getThresholdValue());
                rm.put("thresholdOp", r.getThresholdOp());
                rm.put("durationCount", r.getDurationCount());
                rm.put("recoverCount", r.getRecoverCount());
                rm.put("enabled", r.getEnabled());
                vo.setRule(rm);
            }
        }
        if (alarm.getOrderId() != null) {
            MaintenanceOrder o = orderMapper.selectById(alarm.getOrderId());
            if (o != null) {
                Map<String, Object> om = new LinkedHashMap<>();
                om.put("id", o.getId());
                om.put("orderNo", o.getOrderNo());
                om.put("title", o.getTitle());
                om.put("status", o.getStatus());
                om.put("statusLabel", OrderStatus.labelOf(o.getStatus()));
                om.put("engineerName", o.getEngineerName());
                vo.setOrder(om);
            }
        }
        return vo;
    }

    public List<AlarmHistoryVO> history(Long id, LoginUser user) {
        AlarmDetailVO d = detail(id, user);
        return d.getHistories();
    }

    public List<AlarmVO> deviceAlarms(Long deviceId, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        LambdaQueryWrapper<DeviceAlarm> q = new LambdaQueryWrapper<>();
        scopeService.apply(q, user);
        q.eq(DeviceAlarm::getDeviceId, deviceId).orderByDesc(DeviceAlarm::getFirstTime).last("LIMIT 50");
        return toVOList(alarmMapper.selectList(q));
    }

    public AlarmStatsVO stats(LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        Long engineerId = scopeService.engineerScopeOrNull(user);
        AlarmStatsVO vo = alarmMapper.selectStats(engineerId);
        if (vo == null) vo = new AlarmStatsVO();
        vo.setLevelDistribution(relabel(alarmMapper.selectLevelDist(engineerId),
                k -> AlarmLevel.labelOf(parseInt(k))));
        vo.setTypeDistribution(relabel(alarmMapper.selectTypeDist(engineerId),
                k -> AlarmType.labelOf(parseInt(k))));
        vo.setHourlyTrend(alarmMapper.selectHourlyTrend(engineerId));
        vo.setBuildingRank(alarmMapper.selectBuildingRank(engineerId));
        vo.setDeviceRank(alarmMapper.selectDeviceRank(engineerId));
        return vo;
    }

    public DeviceAlarm require(Long id) {
        DeviceAlarm a = alarmMapper.selectById(id);
        if (a == null) throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "告警不存在");
        return a;
    }

    public void confirm(Long id, AlarmConfirmDTO dto, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        DeviceAlarm alarm = require(id);
        scopeService.assertCanView(alarm, user);
        stateMachine.confirm(alarm, user, dto == null ? null : dto.getRemark());
    }

    public void close(Long id, AlarmCloseDTO dto, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        DeviceAlarm alarm = require(id);
        scopeService.assertCanView(alarm, user);
        if (dto == null || !StringUtils.hasText(dto.getReason())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "关闭告警必须填写关闭原因");
        }
        stateMachine.close(alarm, user, dto.getReason().trim());
    }

    public DeviceAlarm manual(AlarmManualDTO dto, LoginUser user) {
        scopeService.assertCanReadAlarm(user);
        NetworkDevice device = deviceMapper.selectById(dto.getDeviceId());
        if (device == null || Integer.valueOf(1).equals(device.getDeleted())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "关联设备不存在或已被删除");
        }
        if (dto.getAlarmType() == null || dto.getAlarmType() < 1 || dto.getAlarmType() > 9) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "告警类型必须在 1~9 之间");
        }
        if (dto.getAlarmLevel() == null || dto.getAlarmLevel() < 1 || dto.getAlarmLevel() > 4) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "告警等级必须在 1~4 之间");
        }
        return stateMachine.manual(dto, device, user);
    }

    // ---------------- 组装 ----------------
    private List<AlarmVO> toVOList(List<DeviceAlarm> list) {
        if (list.isEmpty()) return new ArrayList<>();
        Set<Long> orderIds = list.stream().map(DeviceAlarm::getOrderId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, MaintenanceOrder> orders = orderIds.isEmpty() ? Map.of()
                : orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(MaintenanceOrder::getId, Function.identity(), (a, b) -> a));
        List<AlarmVO> result = new ArrayList<>();
        for (DeviceAlarm a : list) {
            AlarmVO vo = toVO(a);
            MaintenanceOrder o = a.getOrderId() == null ? null : orders.get(a.getOrderId());
            if (o != null) {
                vo.setOrderNo(o.getOrderNo());
                vo.setOrderStatus(o.getStatus());
                vo.setOrderStatusLabel(OrderStatus.labelOf(o.getStatus()));
            }
            result.add(vo);
        }
        return result;
    }

    public AlarmVO toVO(DeviceAlarm a) {
        AlarmVO vo = new AlarmVO();
        BeanUtils.copyProperties(a, vo);
        vo.setLevelLabel(AlarmLevel.labelOf(a.getAlarmLevel()));
        vo.setLevelTone(AlarmLevel.toneOf(a.getAlarmLevel()));
        vo.setStatusLabel(AlarmStatus.labelOf(a.getStatus()));
        vo.setTypeLabel(AlarmType.labelOf(a.getAlarmType()));
        vo.setSourceLabel(AlarmSource.labelOf(a.getAlarmSource()));
        Integer st = a.getStatus();
        vo.setCanConfirm(st != null && st == 0);
        vo.setCanClose(AlarmStatus.isActive(st));
        vo.setCanCreateOrder(AlarmStatus.isActive(st) && a.getOrderId() == null);
        return vo;
    }

    private List<ChartItemVO> relabel(List<ChartItemVO> src, Function<String, String> mapper) {
        if (src == null) return new ArrayList<>();
        for (ChartItemVO item : src) item.setName(mapper.apply(item.getName()));
        return src;
    }

    private Integer parseInt(String s) {
        try { return Integer.valueOf(s); } catch (Exception e) { return 0; }
    }

    private LocalDateTime parseTime(String s, boolean endOfDay) {
        if (!StringUtils.hasText(s)) return null;
        try {
            if (s.length() <= 10) {
                LocalDate d = LocalDate.parse(s);
                return endOfDay ? d.atTime(LocalTime.MAX) : d.atStartOfDay();
            }
            return LocalDateTime.parse(s.replace('T', ' '), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "时间格式不正确，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    private String actionLabel(Integer type) {
        return switch (type == null ? 0 : type) {
            case 1 -> "触发告警";
            case 2 -> "重复合并";
            case 3 -> "确认告警";
            case 4 -> "告警恢复";
            case 5 -> "关闭告警";
            case 6 -> "创建维修工单";
            case 7 -> "人工上报";
            case 8 -> "规则停用";
            default -> "其他";
        };
    }
}
