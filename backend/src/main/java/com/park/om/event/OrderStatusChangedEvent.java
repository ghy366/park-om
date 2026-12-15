package com.park.om.event;

import lombok.Getter;

/** 工单状态机成功流转后发布，通知模块监听生成消息 */
@Getter
public class OrderStatusChangedEvent {
    private final Long orderId;
    private final String orderNo;
    private final Integer fromStatus;
    private final Integer toStatus;
    private final String action;
    private final Long reporterId;
    private final Long engineerId;

    public OrderStatusChangedEvent(Long orderId, String orderNo, Integer fromStatus, Integer toStatus,
                                   String action, Long reporterId, Long engineerId) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.action = action;
        this.reporterId = reporterId;
        this.engineerId = engineerId;
    }
}
