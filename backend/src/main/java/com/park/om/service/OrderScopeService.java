package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.security.LoginUser;
import org.springframework.stereotype.Service;

/**
 * 工单数据范围控制
 * <p>
 * 角色权限只决定「能不能调接口」，数据范围决定「能看到哪些数据」。
 * 管理员/园区管理员：全部
 * 运维工程师：仅派给自己（engineer_id）的工单
 * 普通用户：仅自己提交（reporter_id）的工单
 */
@Service
public class OrderScopeService {

    /**
     * 给查询条件追加数据范围
     */
    public void applyScope(LambdaQueryWrapper<MaintenanceOrder> wrapper, LoginUser user) {
        if (user.isAdmin() || user.isManager()) {
            return;
        }
        if (user.isEngineer()) {
            wrapper.eq(MaintenanceOrder::getEngineerId, user.getUserId());
        } else {
            wrapper.eq(MaintenanceOrder::getReporterId, user.getUserId());
        }
    }

    /**
     * 单条数据越权校验
     */
    public void assertCanAccess(MaintenanceOrder order, LoginUser user) {
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "工单不存在");
        }
        if (user.isAdmin() || user.isManager()) {
            return;
        }
        Long userId = user.getUserId();
        boolean allowed = user.isEngineer()
                ? userId.equals(order.getEngineerId())
                : userId.equals(order.getReporterId());
        if (!allowed) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "无权访问该工单");
        }
    }
}
