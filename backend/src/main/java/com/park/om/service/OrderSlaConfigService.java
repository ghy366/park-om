package com.park.om.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.park.om.common.ResultCode;
import com.park.om.common.enums.OrderPriority;
import com.park.om.common.enums.OrderStatus;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.SysConfig;
import com.park.om.mapper.SysConfigMapper;
import com.park.om.vo.OrderSlaConfigVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 工单 SLA 配置与期限计算
 * <p>
 * 配置存 sys_config，扫描任务与创建/派单流程共用本类计算期限，
 * 保证「页面看到的规则」与「实际写入工单的期限」永远一致。
 * 配置每次读取都走库（仅 7 行小表），管理员改完立即生效，无需重启。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderSlaConfigService {

    private static final String KEY_ENABLED = "order.sla.enabled";
    private static final String KEY_RULES = "order.sla.config";
    private static final String KEY_WARN_MINUTES = "order.sla.warn.minutes";
    private static final String KEY_NOTIFY_ENABLED = "order.sla.notify.enabled";
    private static final String KEY_REASSIGN_ENABLED = "order.auto.reassign.enabled";
    private static final String KEY_REASSIGN_MINUTES = "order.auto.reassign.minutes";
    private static final String KEY_REASSIGN_MAX = "order.auto.reassign.max";

    private final SysConfigMapper configMapper;
    private final ObjectMapper objectMapper;

    /** 读取当前配置，缺失项回落到代码缺省值 */
    public OrderSlaConfigVO getConfig() {
        OrderSlaConfigVO vo = OrderSlaConfigVO.defaults();
        vo.setEnabled(boolValue(KEY_ENABLED, vo.isEnabled()));
        vo.setNotifyEnabled(boolValue(KEY_NOTIFY_ENABLED, vo.isNotifyEnabled()));
        vo.setAutoReassignEnabled(boolValue(KEY_REASSIGN_ENABLED, vo.isAutoReassignEnabled()));
        vo.setWarnMinutes(intValue(KEY_WARN_MINUTES, vo.getWarnMinutes(), 0, 1440));
        vo.setAutoReassignMinutes(intValue(KEY_REASSIGN_MINUTES, vo.getAutoReassignMinutes(), 1, 10080));
        vo.setMaxReassign(intValue(KEY_REASSIGN_MAX, vo.getMaxReassign(), 1, 10));

        String raw = configMapper.value(KEY_RULES);
        if (StringUtils.hasText(raw)) {
            try {
                List<OrderSlaConfigVO.Rule> rules = objectMapper.readValue(raw,
                        new TypeReference<List<OrderSlaConfigVO.Rule>>() {});
                if (rules != null && !rules.isEmpty()) {
                    rules.sort(Comparator.comparing(r -> r.getPriority() == null ? 9 : r.getPriority()));
                    vo.setRules(rules);
                }
            } catch (Exception e) {
                log.warn("[SLA] 解析 {} 失败，使用缺省规则：{}", KEY_RULES, e.getMessage());
            }
        }
        return vo;
    }

    /** 保存配置：校验取值范围并补齐四个优先级的规则 */
    @Transactional(rollbackFor = Exception.class)
    public OrderSlaConfigVO saveConfig(OrderSlaConfigVO dto) {
        if (dto == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "SLA 配置不能为空");
        }
        if (dto.getWarnMinutes() < 0 || dto.getWarnMinutes() > 1440) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "预警提前量需在 0-1440 分钟之间");
        }
        if (dto.getAutoReassignMinutes() < 1 || dto.getAutoReassignMinutes() > 10080) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "自动改派阈值需在 1-10080 分钟之间");
        }
        if (dto.getMaxReassign() < 1 || dto.getMaxReassign() > 10) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "单工单最大改派次数需在 1-10 之间");
        }

        List<OrderSlaConfigVO.Rule> defaults = OrderSlaConfigVO.defaults().getRules();
        List<OrderSlaConfigVO.Rule> normalized = new ArrayList<>();
        for (int priority = 1; priority <= 4; priority++) {
            OrderSlaConfigVO.Rule rule = findRule(dto.getRules(), priority);
            if (rule == null) {
                rule = findRule(defaults, priority);
            }
            if (rule.getRespondMinutes() == null || rule.getRespondMinutes() < 1 || rule.getRespondMinutes() > 1440) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                        OrderPriority.labelOf(priority) + "优先级的响应时限需在 1-1440 分钟之间");
            }
            if (rule.getResolveHours() == null || rule.getResolveHours() < 1 || rule.getResolveHours() > 720) {
                throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                        OrderPriority.labelOf(priority) + "优先级的处理时限需在 1-720 小时之间");
            }
            normalized.add(rule);
        }
        dto.setRules(normalized);

        try {
            upsert(KEY_RULES, "SLA 时限规则", objectMapper.writeValueAsString(normalized),
                    "json", "按优先级配置响应时限（分钟）与处理时限（小时）");
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "SLA 规则序列化失败：" + e.getMessage());
        }
        upsert(KEY_ENABLED, "SLA 时限管理开关", String.valueOf(dto.isEnabled()),
                "boolean", "按优先级计算响应/处理期限，关闭后不再预警与自动改派");
        upsert(KEY_NOTIFY_ENABLED, "SLA 分级超时通知", String.valueOf(dto.isNotifyEnabled()),
                "boolean", "按 预警 / 刚逾期 / 逾期30分钟 / 逾期2小时 分级通知并逐级升级");
        upsert(KEY_WARN_MINUTES, "SLA 预警提前量", String.valueOf(dto.getWarnMinutes()),
                "number", "距期限不足该分钟数时推送即将逾期预警");
        upsert(KEY_REASSIGN_ENABLED, "逾期自动改派开关", String.valueOf(dto.isAutoReassignEnabled()),
                "boolean", "超过阈值仍未接单或未处理时自动改派给其他工程师");
        upsert(KEY_REASSIGN_MINUTES, "自动改派阈值", String.valueOf(dto.getAutoReassignMinutes()),
                "number", "逾期超过该分钟数触发自动改派");
        upsert(KEY_REASSIGN_MAX, "单工单最大改派次数", String.valueOf(dto.getMaxReassign()),
                "number", "达到上限后只通知不再改派，避免工单反复流转");
        return getConfig();
    }

    /** 响应时限（分钟） */
    public int respondMinutesOf(Integer priority) {
        Integer v = getConfig().ruleOf(priority).getRespondMinutes();
        return v == null ? 60 : v;
    }

    /** 处理时限（小时） */
    public int resolveHoursOf(Integer priority) {
        Integer v = getConfig().ruleOf(priority).getResolveHours();
        return v == null ? 8 : v;
    }

    public LocalDateTime expectTimeFrom(OrderSlaConfigVO cfg, Integer priority, LocalDateTime base) {
        if (base == null) return null;
        return base.plusHours(cfg.ruleOf(priority).getResolveHours() == null
                ? 8 : cfg.ruleOf(priority).getResolveHours());
    }

    public LocalDateTime respondDeadlineFrom(OrderSlaConfigVO cfg, Integer priority, LocalDateTime base) {
        if (base == null) return null;
        Integer minutes = cfg.ruleOf(priority).getRespondMinutes();
        return base.plusMinutes(minutes == null ? 60 : minutes);
    }

    /**
     * 当前工单的有效 SLA 期限
     * <ul>
     *   <li>待派单：审核时间 + 响应时限（审核后迟迟不派单）</li>
     *   <li>待接单：响应期限（派单后迟迟不接单）</li>
     *   <li>处理中 / 待验收：处理期限（expect_time）</li>
     * </ul>
     */
    public LocalDateTime deadlineOf(MaintenanceOrder order, OrderSlaConfigVO cfg) {
        if (order == null || order.getStatus() == null) return null;
        int priority = order.getPriority() == null ? 3 : order.getPriority();
        Integer status = order.getStatus();
        if (Objects.equals(status, OrderStatus.PENDING_DISPATCH.getCode())) {
            LocalDateTime base = order.getAuditTime() != null ? order.getAuditTime() : order.getCreateTime();
            return respondDeadlineFrom(cfg, priority, base);
        }
        if (Objects.equals(status, OrderStatus.PENDING_ACCEPT.getCode())) {
            if (order.getRespondDeadline() != null) return order.getRespondDeadline();
            LocalDateTime base = order.getDispatchTime() != null ? order.getDispatchTime() : order.getCreateTime();
            return respondDeadlineFrom(cfg, priority, base);
        }
        if (Objects.equals(status, OrderStatus.PROCESSING.getCode())
                || Objects.equals(status, OrderStatus.PENDING_VERIFY.getCode())) {
            if (order.getExpectTime() != null) return order.getExpectTime();
            LocalDateTime base = order.getDispatchTime() != null ? order.getDispatchTime() : order.getCreateTime();
            return expectTimeFrom(cfg, priority, base);
        }
        return null;
    }

    private OrderSlaConfigVO.Rule findRule(List<OrderSlaConfigVO.Rule> rules, int priority) {
        if (rules == null) return null;
        return rules.stream()
                .filter(r -> r != null && Objects.equals(r.getPriority(), priority))
                .findFirst().orElse(null);
    }

    private boolean boolValue(String key, boolean defaultValue) {
        try {
            String v = configMapper.value(key);
            return v == null ? defaultValue : Boolean.parseBoolean(v.trim());
        } catch (Exception e) {
            log.debug("[SLA] 读取 {} 失败，使用缺省值：{}", key, e.getMessage());
            return defaultValue;
        }
    }

    private int intValue(String key, int defaultValue, int min, int max) {
        try {
            String v = configMapper.value(key);
            if (v == null) return defaultValue;
            int parsed = Integer.parseInt(v.trim());
            return Math.max(min, Math.min(max, parsed));
        } catch (Exception e) {
            log.debug("[SLA] 读取 {} 失败，使用缺省值：{}", key, e.getMessage());
            return defaultValue;
        }
    }

    /** 配置项不存在时自动补齐，避免漏执行 SQL 导致保存静默失效 */
    private void upsert(String key, String name, String value, String type, String remark) {
        int rows = configMapper.setValue(key, value);
        if (rows > 0) return;
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigName(name);
        config.setConfigValue(value);
        config.setConfigType(type);
        config.setRemark(remark);
        config.setCreateTime(LocalDateTime.now());
        config.setUpdateTime(LocalDateTime.now());
        configMapper.insert(config);
    }
}
