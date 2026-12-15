package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.AlarmLevel;
import com.park.om.common.enums.AlarmSource;
import com.park.om.common.enums.AlarmStatus;
import com.park.om.common.enums.AlarmType;
import com.park.om.common.enums.NotifyType;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.AlarmOrderDTO;
import com.park.om.dto.OrderCreateDTO;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.FaultType;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.mapper.DeviceAlarmMapper;
import com.park.om.mapper.FaultTypeMapper;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * 告警 → 工单联动。
 *
 * 关键约束：
 * 1) 工单只通过第五阶段 OrderService.create() 创建，初始状态 10 由该服务写入；
 *    本类绝不调用 setStatus，也不绕过 OrderStateMachine。
 * 2) 告警与工单双向关联（device_alarm.order_id + maintenance_order.alarm_id），
 *    与创建动作在同一个事务里，任何失败一起回滚，不会留下无效关联 ID。
 * 3) 同一告警只要存在「非终态」关联工单就拒绝重复创建；旧工单进入
 *    60已完成 / 70已驳回 / 80已取消 后允许重新创建一轮。
 * 4) 工单完成 ≠ 设备恢复：本类不修改告警状态，恢复只由监控检测或人工确认决定。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmOrderLinkService {

    private final DeviceAlarmMapper alarmMapper;
    private final MaintenanceOrderMapper orderMapper;
    private final FaultTypeMapper faultTypeMapper;
    private final OrderService orderService;
    private final AlarmStateMachine stateMachine;
    private final AlarmScopeService scopeService;
    private final NotificationService notificationService;
    private final Map<Long, Object> locks = new ConcurrentHashMap<>();

    private static final List<Integer> TERMINAL = List.of(60, 70, 80);

    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(Long alarmId, AlarmOrderDTO dto, LoginUser user) {
        // 后端业务层权限校验（Controller 上还有 @PreAuthorize）
        if (!user.getPermissions().contains("alarm:order")) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "没有告警转工单权限");
        }
        synchronized (locks.computeIfAbsent(alarmId, k -> new Object())) {
            DeviceAlarm alarm = alarmMapper.selectById(alarmId);
            if (alarm == null) throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "告警不存在");
            scopeService.assertCanView(alarm, user);
            if (AlarmStatus.isFinal(alarm.getStatus())) {
                throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                        "告警已处于「" + AlarmStatus.labelOf(alarm.getStatus()) + "」，不能创建维修工单");
            }
            // 检查历史关联：只要还有有效（非终态、未删除）工单就拒绝
            Long active = orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                    .eq(MaintenanceOrder::getAlarmId, alarmId)
                    .eq(MaintenanceOrder::getDeleted, 0)
                    .notIn(MaintenanceOrder::getStatus, TERMINAL));
            if (active != null && active > 0) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(),
                        "该告警已有关联的处理中工单，不能重复创建");
            }
            if (alarm.getOrderId() != null) {
                MaintenanceOrder old = orderMapper.selectById(alarm.getOrderId());
                if (old != null && !Integer.valueOf(1).equals(old.getDeleted())
                        && !TERMINAL.contains(old.getStatus())) {
                    throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(),
                            "该告警已有关联的处理中工单 " + old.getOrderNo());
                }
            }

            OrderCreateDTO create = new OrderCreateDTO();
            create.setTitle(trim(StringUtils.hasText(dto.getTitle()) ? dto.getTitle()
                    : "【告警转单】" + alarm.getAlarmTitle() + "（" + alarm.getAlarmNo() + "）", 100));
            create.setFaultTypeId(dto.getFaultTypeId() != null ? dto.getFaultTypeId() : resolveFaultType(alarm));
            create.setFaultDesc(StringUtils.hasText(dto.getFaultDesc()) ? dto.getFaultDesc() : buildDesc(alarm));
            create.setFaultTime(alarm.getFirstTime() == null ? LocalDateTime.now() : alarm.getFirstTime());
            create.setDeviceId(alarm.getDeviceId());
            create.setReporterPhone(StringUtils.hasText(dto.getReporterPhone()) ? dto.getReporterPhone() : user.getPhone());

            // 复用第五阶段创建服务：状态 10、报修人、位置推导、流转记录都在那里完成
            Long orderId = orderService.create(create, user);

            // 同一个事务内补齐双向关联；失败时两步一起回滚
            orderMapper.update(null, new LambdaUpdateWrapper<MaintenanceOrder>()
                    .eq(MaintenanceOrder::getId, orderId)
                    .set(MaintenanceOrder::getAlarmId, alarmId)
                    .set(MaintenanceOrder::getSource, 2));
            alarmMapper.update(null, new LambdaUpdateWrapper<DeviceAlarm>()
                    .eq(DeviceAlarm::getId, alarmId)
                    .set(DeviceAlarm::getOrderId, orderId)
                    .set(DeviceAlarm::getUpdateTime, LocalDateTime.now()));
            stateMachine.writeHistory(alarmId, 6, alarm.getStatus(), alarm.getStatus(),
                    user.getRealName(), "创建维修工单（状态 10 待审核），工单ID=" + orderId
                            + "；告警状态未因子单创建而自动恢复", 0,
                    "ORDER-" + alarmId + "-" + orderId);
            try {
                notificationService.send(user.getUserId(), NotifyType.ORDER_CREATED,
                        "告警转工单已创建", "告警 " + alarm.getAlarmNo() + " 已生成维修工单，等待审核",
                        alarmId, orderId, false);
            } catch (Exception e) {
                log.warn("[ALARM-ORDER] 通知生成失败（不影响关联）：{}", e.getMessage());
            }
            log.info("[ALARM-ORDER] 告警 {} 转工单 {} 成功，状态 {}", alarm.getAlarmNo(), orderId,
                    OrderStatus.PENDING_AUDIT.getCode());
            return orderId;
        }
    }

    /** 按告警类型匹配故障类型字典，找不到则取第一个启用项 */
    private Long resolveFaultType(DeviceAlarm alarm) {
        List<FaultType> types = faultTypeMapper.selectList(new LambdaQueryWrapper<FaultType>()
                .eq(FaultType::getStatus, 1).orderByAsc(FaultType::getSort));
        if (types.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "没有可用的故障类型，无法创建工单");
        }
        String label = AlarmType.labelOf(alarm.getAlarmType());
        for (FaultType t : types) {
            if (t.getTypeName() != null && (label.contains(t.getTypeName()) || t.getTypeName().contains(label))) {
                return t.getId();
            }
        }
        return types.get(0).getId();
    }

    private String buildDesc(DeviceAlarm alarm) {
        return "由告警自动转入报修。告警编号：" + alarm.getAlarmNo()
                + "；告警类型：" + AlarmType.labelOf(alarm.getAlarmType())
                + "；等级：" + AlarmLevel.labelOf(alarm.getAlarmLevel())
                + "；来源：" + AlarmSource.labelOf(alarm.getAlarmSource())
                + (Integer.valueOf(1).equals(alarm.getIsMock()) ? "（MOCK 模拟监控数据，非真实 SNMP 采集）" : "")
                + "；设备：" + alarm.getDeviceName() + "（" + alarm.getDeviceIp() + "）"
                + "；位置：" + (alarm.getBuildingName() == null ? "未标注" : alarm.getBuildingName())
                + "；首次发生：" + alarm.getFirstTime()
                + "；触发规则：" + (alarm.getRuleName() == null ? "人工上报" : alarm.getRuleName())
                + "；告警内容：" + (alarm.getAlarmContent() == null ? "" : alarm.getAlarmContent());
    }

    private String trim(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }
}
