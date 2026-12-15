package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 工单 SLA 配置
 * <p>
 * 存在 sys_config 中，管理员在线修改后下一轮扫描立即生效。
 * 响应时限按优先级控制「派单后多久必须接单」，处理时限控制「多久必须完成」。
 */
@Data
public class OrderSlaConfigVO implements Serializable {

    /** SLA 时限管理总开关 */
    private boolean enabled = true;

    /** 分级超时通知开关 */
    private boolean notifyEnabled = true;

    /** 逾期自动改派开关 */
    private boolean autoReassignEnabled = true;

    /** 距期限不足该分钟数时推送预警 */
    private int warnMinutes = 10;

    /** 逾期超过该分钟数触发自动改派 */
    private int autoReassignMinutes = 30;

    /** 单工单最大自动改派次数 */
    private int maxReassign = 2;

    /** 按优先级的时限规则 */
    private List<Rule> rules = new ArrayList<>();

    @Data
    public static class Rule implements Serializable {
        /** 1紧急 2高 3普通 4低 */
        private Integer priority;
        /** 响应时限（分钟） */
        private Integer respondMinutes;
        /** 处理时限（小时） */
        private Integer resolveHours;
    }

    /** 缺省规则：紧急 15 分钟/2 小时，高 30 分钟/4 小时，普通 60 分钟/8 小时，低 120 分钟/24 小时 */
    public static OrderSlaConfigVO defaults() {
        OrderSlaConfigVO vo = new OrderSlaConfigVO();
        vo.getRules().add(rule(1, 15, 2));
        vo.getRules().add(rule(2, 30, 4));
        vo.getRules().add(rule(3, 60, 8));
        vo.getRules().add(rule(4, 120, 24));
        return vo;
    }

    private static Rule rule(int priority, int respondMinutes, int resolveHours) {
        Rule rule = new Rule();
        rule.setPriority(priority);
        rule.setRespondMinutes(respondMinutes);
        rule.setResolveHours(resolveHours);
        return rule;
    }

    /** 取某优先级的规则，缺失时回落到普通优先级，再缺失用缺省值 */
    public Rule ruleOf(Integer priority) {
        int code = priority == null ? 3 : priority;
        Rule fallback = null;
        for (Rule rule : rules) {
            if (rule.getPriority() == null) continue;
            if (rule.getPriority() == code) return rule;
            if (rule.getPriority() == 3) fallback = rule;
        }
        if (fallback != null) return fallback;
        for (Rule rule : defaults().getRules()) {
            if (rule.getPriority() == code) return rule;
        }
        return defaults().getRules().get(2);
    }

    public int respondMinutesOf(Integer priority) {
        Integer value = ruleOf(priority).getRespondMinutes();
        return value == null ? 60 : value;
    }

    public int resolveHoursOf(Integer priority) {
        Integer value = ruleOf(priority).getResolveHours();
        return value == null ? 8 : value;
    }
}
