package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.park.om.common.enums.NotifyType;
import com.park.om.common.enums.OrderPriority;
import com.park.om.common.enums.OrderStatus;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.mapper.MaintenanceOrderMapper;
import com.park.om.mapper.SysUserMapper;
import com.park.om.vo.OrderSlaConfigVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 工单 SLA 扫描与分级升级
 * <p>
 * 每轮只处理「待派单 / 待接单 / 处理中」三类在办工单：
 * <ol>
 *   <li>按优先级取有效期限，计算剩余/逾期分钟数；</li>
 *   <li>按 即将逾期 → 刚逾期 → 逾期30分钟 → 逾期2小时 逐级通知，同阶段只通知一次；</li>
 *   <li>逾期超过阈值且未达最大改派次数时，调用 {@link OrderService#autoReassign} 改派。</li>
 * </ol>
 * 通知阶段用 sla_notify_stage 做条件更新（CAS）去重，多节点或手动触发也不会重复推送。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderSlaService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final OrderSlaConfigService configService;
    private final MaintenanceOrderMapper orderMapper;
    private final NotificationService notificationService;
    private final SysUserMapper userMapper;
    private final OrderService orderService;

    private final AtomicBoolean running = new AtomicBoolean(false);

    /** 定时扫描：默认 60 秒一轮，启动后延迟 45 秒，避免与初始化抢资源 */
    @Scheduled(fixedDelayString = "${order.sla.scan-ms:60000}", initialDelay = 45000)
    public void scheduledScan() {
        try {
            Map<String, Object> result = scan();
            if (!Boolean.TRUE.equals(result.get("busy")) && !Boolean.TRUE.equals(result.get("skipped"))) {
                log.info("[SLA] 本轮完成：在办工单={} 预警={} 升级={} 自动改派={} 无可用工程师={}",
                        result.get("scanned"), result.get("warned"), result.get("escalated"),
                        result.get("reassigned"), result.get("noEngineer"));
            }
        } catch (Exception e) {
            log.error("[SLA] 扫描异常（不影响下一轮）：{}", e.getMessage(), e);
        }
    }

    /** 手动触发或定时执行一次扫描（管理员可在页面上立即验证） */
    public Map<String, Object> scan() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scanTime", LocalDateTime.now().toString());
        if (!running.compareAndSet(false, true)) {
            result.put("busy", true);
            result.put("message", "上一轮 SLA 扫描尚未结束，本次跳过");
            return result;
        }
        try {
            OrderSlaConfigVO cfg = configService.getConfig();
            if (!cfg.isEnabled()) {
                result.put("skipped", true);
                result.put("message", "SLA 时限管理已关闭");
                return result;
            }
            List<MaintenanceOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<MaintenanceOrder>()
                    .in(MaintenanceOrder::getStatus,
                            OrderStatus.PENDING_DISPATCH.getCode(),
                            OrderStatus.PENDING_ACCEPT.getCode(),
                            OrderStatus.PROCESSING.getCode()));
            int warned = 0;
            int escalated = 0;
            int reassigned = 0;
            int noEngineer = 0;
            for (MaintenanceOrder order : orders) {
                try {
                    LocalDateTime deadline = configService.deadlineOf(order, cfg);
                    if (deadline == null) continue;
                    long remaining = Duration.between(LocalDateTime.now(), deadline).toMinutes();
                    if (remaining > cfg.getWarnMinutes()) continue;

                    int target = stageOf(remaining);
                    int current = order.getSlaNotifyStage() == null ? 0 : order.getSlaNotifyStage();
                    if (cfg.isNotifyEnabled() && target > current && markStage(order, current, target)) {
                        notifyOverdue(order, target, deadline, remaining);
                        if (target == 1) warned++; else escalated++;
                    }

                    long overdue = -remaining;
                    int reassignCount = order.getReassignCount() == null ? 0 : order.getReassignCount();
                    if (cfg.isAutoReassignEnabled() && overdue >= cfg.getAutoReassignMinutes()
                            && reassignCount < cfg.getMaxReassign()) {
                        OrderService.ReassignResult outcome = orderService.autoReassign(order.getId(), cfg);
                        if (outcome == null) {
                            noEngineer++;
                        } else {
                            reassigned++;
                            notifyReassign(order, outcome);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[SLA] 工单 {} 扫描失败（继续下一单）：{}", order.getOrderNo(), e.getMessage());
                }
            }
            result.put("scanned", orders.size());
            result.put("warned", warned);
            result.put("escalated", escalated);
            result.put("reassigned", reassigned);
            result.put("noEngineer", noEngineer);
            result.put("message", "扫描完成");
            return result;
        } finally {
            running.set(false);
        }
    }

    /**
     * 阶段：1 即将逾期（预警窗口内）；2 刚逾期（<30 分钟）；
     * 3 逾期 30 分钟；4 逾期 2 小时及以上
     */
    private int stageOf(long remainingMinutes) {
        if (remainingMinutes > 0) return 1;
        long overdue = -remainingMinutes;
        if (overdue < 30) return 2;
        if (overdue < 120) return 3;
        return 4;
    }

    /** 只允许阶段前进，用旧阶段做条件更新，天然去重 */
    private boolean markStage(MaintenanceOrder order, int current, int target) {
        LambdaUpdateWrapper<MaintenanceOrder> update = new LambdaUpdateWrapper<>();
        update.eq(MaintenanceOrder::getId, order.getId())
                .set(MaintenanceOrder::getSlaNotifyStage, target);
        if (current == 0) {
            update.and(w -> w.eq(MaintenanceOrder::getSlaNotifyStage, 0)
                    .or().isNull(MaintenanceOrder::getSlaNotifyStage));
        } else {
            update.eq(MaintenanceOrder::getSlaNotifyStage, current);
        }
        return orderMapper.update(null, update) > 0;
    }

    private void notifyOverdue(MaintenanceOrder order, int stage, LocalDateTime deadline, long remaining) {
        String title = switch (stage) {
            case 1 -> "工单即将逾期：" + order.getOrderNo();
            case 2 -> "工单已逾期：" + order.getOrderNo();
            case 3 -> "工单逾期 30 分钟未处理：" + order.getOrderNo();
            default -> "工单逾期 2 小时未处理：" + order.getOrderNo();
        };
        String timeText = remaining > 0
                ? "剩余 " + remaining + " 分钟"
                : "已逾期 " + formatDuration(-remaining);
        String content = "《" + order.getTitle() + "》 优先级" + OrderPriority.labelOf(order.getPriority())
                + " · 当前状态「" + OrderStatus.labelOf(order.getStatus()) + "」"
                + " · 期限 " + deadline.format(TIME_FMT) + "（" + timeText + "）"
                + " · 工程师：" + (order.getEngineerName() == null ? "未指派" : order.getEngineerName());

        Set<Long> targets = new LinkedHashSet<>();
        if (order.getEngineerId() != null) targets.add(order.getEngineerId());
        if (stage >= 2) targets.addAll(roleUserIds("MANAGER"));
        if (stage >= 3) targets.addAll(roleUserIds("ADMIN"));
        if (stage == 1 && targets.isEmpty()) targets.addAll(roleUserIds("MANAGER"));
        for (Long userId : targets) {
            notificationService.send(userId, NotifyType.ORDER_SLA, title, content,
                    null, order.getId(), false);
        }
        log.info("[SLA] 工单 {} 进入阶段 {}（{}），通知 {} 人", order.getOrderNo(), stage, timeText, targets.size());
    }

    private void notifyReassign(MaintenanceOrder order, OrderService.ReassignResult outcome) {
        String title = "工单已自动改派：" + order.getOrderNo();
        String content = "《" + order.getTitle() + "》因超时未处理，系统已自动改派给 "
                + outcome.engineerName()
                + (outcome.previousEngineerId() != null ? "（原工程师 ID " + outcome.previousEngineerId() + "）" : "（原为待派单）")
                + "，请新工程师及时接单处理。";
        Set<Long> targets = new LinkedHashSet<>();
        targets.add(outcome.engineerId());
        if (outcome.previousEngineerId() != null) targets.add(outcome.previousEngineerId());
        targets.addAll(roleUserIds("MANAGER"));
        for (Long userId : targets) {
            notificationService.send(userId, NotifyType.ORDER_REASSIGN, title, content,
                    null, order.getId(), false);
        }
        log.info("[SLA] 工单 {} 自动改派给 {}（ID {}），原工程师 {}",
                order.getOrderNo(), outcome.engineerName(), outcome.engineerId(), outcome.previousEngineerId());
    }

    private Set<Long> roleUserIds(String roleCode) {
        try {
            return new LinkedHashSet<>(userMapper.selectUserIdsByRole(roleCode));
        } catch (Exception e) {
            log.warn("[SLA] 查询角色 {} 用户失败：{}", roleCode, e.getMessage());
            return new HashSet<>();
        }
    }

    private String formatDuration(long minutes) {
        if (minutes < 60) return minutes + " 分钟";
        long hours = minutes / 60;
        long rest = minutes % 60;
        return rest == 0 ? hours + " 小时" : hours + " 小时 " + rest + " 分钟";
    }
}
