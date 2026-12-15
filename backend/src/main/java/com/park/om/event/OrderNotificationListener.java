package com.park.om.event;

import com.park.om.common.enums.NotifyType;
import com.park.om.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 事务提交后才发通知，工单回滚不会留下幽灵消息 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotificationListener {

    private final NotificationService notificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(OrderStatusChangedEvent e) {
        try {
            String title = "工单状态变化：" + e.getOrderNo();
            String content = e.getAction() + "（" + e.getFromStatus() + " → " + e.getToStatus() + "）";
            NotifyType type = e.getToStatus() != null && e.getToStatus() == 60
                    ? NotifyType.ORDER_VERIFY : NotifyType.ORDER_STATUS;
            if (e.getReporterId() != null) {
                notificationService.send(e.getReporterId(), type, title, content, null, e.getOrderId(), false);
            }
            if (e.getEngineerId() != null && !e.getEngineerId().equals(e.getReporterId())) {
                notificationService.send(e.getEngineerId(), type, title, content, null, e.getOrderId(), false);
            }
        } catch (Exception ex) {
            log.warn("[NOTIFY] 工单状态通知生成失败（不影响工单）：{}", ex.getMessage());
        }
    }
}
