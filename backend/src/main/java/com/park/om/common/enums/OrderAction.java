package com.park.om.common.enums;

import java.util.Set;

/**
 * 工单可执行动作，与状态流转一一绑定
 * <p>
 * 所有状态变更必须经过状态机，不允许在业务代码里直接 setStatus。
 * from 用 Set 表达，是因为「派单」既可作用于待派单，也可作用于已退回。
 */
public enum OrderAction {

    /** 审核通过：10 -> 20 */
    AUDIT_PASS("审核通过", Set.of(10), 20, 2, "order:review"),

    /** 审核驳回：10 -> 70 */
    AUDIT_REJECT("审核驳回", Set.of(10), 70, 3, "order:review"),

    /** 首次派单：20 -> 30 */
    DISPATCH("派单", Set.of(20), 30, 4, "order:dispatch"),

    /** 退回后重新派单：90 -> 30 */
    REDISPATCH("重新派单", Set.of(90), 30, 4, "order:dispatch"),

    /** 工程师接单：30 -> 40 */
    ACCEPT("接单", Set.of(30), 40, 5, "order:accept"),

    /** 超时自动改派：待接单 / 处理中超时后转给其他工程师，重新进入待接单：30/40 -> 30 */
    REASSIGN("超时自动改派", Set.of(30, 40), 30, 4, "order:dispatch"),

    /** 工程师退回：30 -> 90 */
    ENGINEER_RETURN("工程师退回", Set.of(30), 90, 10, "order:accept"),

    /** 提交维修结果：40 -> 50 */
    SUBMIT_RESULT("提交维修结果", Set.of(40), 50, 7, "order:process"),

    /** 用户验收通过：50 -> 60 */
    VERIFY_PASS("验收通过", Set.of(50), 60, 8, "order:verify"),

    /** 用户验收不通过：50 -> 90 */
    VERIFY_REJECT("验收不通过", Set.of(50), 90, 10, "order:verify"),

    /** 撤销工单：10/20 -> 80（仅未进入处理流程前允许） */
    CANCEL("撤销工单", Set.of(10, 20), 80, 11, "order:cancel");

    private final String label;
    private final Set<Integer> fromStatuses;
    private final Integer toStatus;
    private final Integer processType;
    private final String permission;

    OrderAction(String label, Set<Integer> fromStatuses, Integer toStatus, Integer processType, String permission) {
        this.label = label;
        this.fromStatuses = fromStatuses;
        this.toStatus = toStatus;
        this.processType = processType;
        this.permission = permission;
    }

    public String getLabel() {
        return label;
    }

    public Set<Integer> getFromStatuses() {
        return fromStatuses;
    }

    public Integer getToStatus() {
        return toStatus;
    }

    public Integer getProcessType() {
        return processType;
    }

    public String getPermission() {
        return permission;
    }

    public boolean allows(Integer currentStatus) {
        return currentStatus != null && fromStatuses.contains(currentStatus);
    }

    /** 生成「当前状态不允许该操作」的可读提示 */
    public String rejectMessage(Integer currentStatus) {
        return "工单当前状态为「" + OrderStatus.labelOf(currentStatus) + "」，不允许执行「" + label + "」";
    }
}
