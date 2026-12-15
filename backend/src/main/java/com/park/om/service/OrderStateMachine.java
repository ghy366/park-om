package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.OrderAction;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.OrderProcess;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.mapper.OrderProcessMapper;
import com.park.om.security.LoginUser;
import com.park.om.event.OrderStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Consumer;

/**
 * 工单状态机
 * <p>
 * 全系统唯一允许修改 {@code maintenance_order.status} 的入口。任何 Controller /
 * Service 都不得直接 setStatus，避免出现「状态跳过校验」「流转记录与状态不一致」。
 *
 * <p>一次流转固定做五件事：
 * <ol>
 *   <li>校验动作是否允许作用于当前状态；</li>
 *   <li>用「WHERE id = ? AND status = 原状态」做条件更新（CAS），并发下只有一个能成功；</li>
 *   <li>更新工单状态与本次动作附带的业务字段；</li>
 *   <li>写入 order_process 流转记录（与工单更新同一事务）；</li>
 *   <li>事务提交或一并回滚，保证状态与流转记录永远一致。</li>
 * </ol>
 *
 * <p><b>日志策略</b>：order_process 是业务流转留痕，必须与工单状态同事务——
 * 业务失败时不能留下「已派单」的假记录。系统级操作日志 operation_log 由
 * {@code OperationLogAspect} 在 Controller 层记录，不参与业务事务，
 * 因此即使业务回滚，仍能查到「谁在什么时间尝试做了什么、失败原因是什么」。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStateMachine {

    private final MaintenanceOrderMapper orderMapper;
    private final OrderProcessMapper processMapper;
    /** 第六阶段：状态变化通知（事务提交后异步消费，不影响原有状态机逻辑） */
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 执行一次状态流转
     *
     * @param order       数据库中的工单（调用方已校验数据范围）
     * @param action      要执行的动作
     * @param operator    当前操作人
     * @param content     写进流转记录的说明
     * @param extraFields 本次动作附带的业务字段（审核人、派单人、维修结果等），可为 null
     */
    @Transactional(rollbackFor = Exception.class)
    public void transit(MaintenanceOrder order,
                        OrderAction action,
                        LoginUser operator,
                        String content,
                        Consumer<LambdaUpdateWrapper<MaintenanceOrder>> extraFields) {

        Integer current = order.getStatus();
        if (!action.allows(current)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    action.rejectMessage(current));
        }
        if (OrderStatus.isFinal(current)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单已处于终态「" + OrderStatus.labelOf(current) + "」，不能再变更");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lastTime = processMapper.selectLastTime(order.getId());

        LambdaUpdateWrapper<MaintenanceOrder> update = new LambdaUpdateWrapper<>();
        update.eq(MaintenanceOrder::getId, order.getId())
                .eq(MaintenanceOrder::getStatus, current)
                .set(MaintenanceOrder::getStatus, action.getToStatus())
                .set(MaintenanceOrder::getUpdateTime, now);
        if (extraFields != null) {
            extraFields.accept(update);
        }

        // 条件更新：并发场景下第二个请求的 rows 为 0，必须报错而不是覆盖
        int rows = orderMapper.update(null, update);
        if (rows == 0) {
            log.warn("工单 {} 状态流转失败：期望状态 {}，动作 {}，可能是并发操作",
                    order.getOrderNo(), current, action.name());
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR.getCode(),
                    "工单状态已被其他操作变更，请刷新后重试");
        }

        OrderProcess process = new OrderProcess();
        process.setOrderId(order.getId());
        process.setProcessType(action.getProcessType());
        process.setOperatorId(operator.getUserId());
        process.setOperatorName(operator.getRealName());
        process.setOperatorRole(resolveRole(operator));
        process.setContent(content);
        process.setOldStatus(current);
        process.setNewStatus(action.getToStatus());
        process.setCostMinutes(lastTime == null ? null
                : (int) Math.max(0, Duration.between(lastTime, now).toMinutes()));
        process.setCreateTime(now);
        processMapper.insert(process);

        // 让内存对象与数据库保持一致，方便调用方继续使用
        order.setStatus(action.getToStatus());
        order.setUpdateTime(now);

        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                order.getId(), order.getOrderNo(), current, action.getToStatus(),
                action.getLabel(), order.getReporterId(), order.getEngineerId()));
    }

    private String resolveRole(LoginUser user) {
        if (user.isAdmin()) {
            return "ADMIN";
        }
        if (user.isManager()) {
            return "MANAGER";
        }
        if (user.isEngineer()) {
            return "ENGINEER";
        }
        return "USER";
    }
}
