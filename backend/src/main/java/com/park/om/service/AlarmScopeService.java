package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 告警数据范围控制（在 @PreAuthorize 接口权限之外的第二层）。
 * ADMIN / MANAGER：全园区告警。
 * ENGINEER：只能看「关联工单派给自己」的告警，其余一律不可见。
 * USER：无 alarm:* 权限，接口层已返回 403；此处再次兜底拒绝。
 */
@Service
@RequiredArgsConstructor
public class AlarmScopeService {

    private final MaintenanceOrderMapper orderMapper;

    public void assertCanReadAlarm(LoginUser user) {
        if (user.isAdmin() || user.isManager() || user.isEngineer()) return;
        throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "没有查看告警的权限");
    }

    /** 统计/图表使用：ENGINEER 返回自己的 userId，其他人返回 null 表示不限 */
    public Long engineerScopeOrNull(LoginUser user) {
        return user.isEngineer() && !user.isAdmin() && !user.isManager() ? user.getUserId() : null;
    }

    public void apply(LambdaQueryWrapper<DeviceAlarm> q, LoginUser user) {
        Long engineerId = engineerScopeOrNull(user);
        if (engineerId != null) {
            // 拼接的是服务端 Long，不接受任何前端字符串
            q.inSql(DeviceAlarm::getId,
                    "SELECT a.id FROM device_alarm a JOIN maintenance_order o ON o.id = a.order_id "
                            + "WHERE o.engineer_id = " + engineerId + " AND o.deleted = 0");
        }
    }

    public void assertCanView(DeviceAlarm alarm, LoginUser user) {
        if (user.isAdmin() || user.isManager()) return;
        if (user.isEngineer()) {
            if (alarm.getOrderId() == null) {
                throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能查看关联自己工单的告警");
            }
            MaintenanceOrder order = orderMapper.selectById(alarm.getOrderId());
            if (order == null || !user.getUserId().equals(order.getEngineerId())) {
                throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能查看关联自己工单的告警");
            }
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "没有查看告警的权限");
    }
}
