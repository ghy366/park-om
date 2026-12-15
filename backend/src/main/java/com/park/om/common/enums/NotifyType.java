package com.park.om.common.enums;

import lombok.Getter;

/** 通知类型，与 notification_message.notify_type 一致 */
@Getter
public enum NotifyType {
    NEW_ALARM("新告警"),
    URGENT_ALARM("紧急告警"),
    ALARM_RECOVER("告警恢复"),
    ORDER_CREATED("工单创建"),
    ORDER_STATUS("工单状态变化"),
    ORDER_VERIFY("工单验收"),
    ORDER_SLA("工单超时提醒"),
    ORDER_REASSIGN("工单自动改派"),
    SYSTEM("系统通知");

    private final String label;
    NotifyType(String label) { this.label = label; }
}
