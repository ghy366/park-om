package com.park.om.common.enums;

/**
 * 工单状态
 * <p>
 * 状态机只允许通过 {@link com.park.om.service.OrderStateMachine} 变更，
 * 任何 Controller 都不得直接写 status 字段。
 */
public enum OrderStatus {

    /** 用户提交报修后的初始状态 */
    PENDING_AUDIT(10, "待审核"),
    /** 审核通过，等待管理员派单 */
    PENDING_DISPATCH(20, "待派单"),
    /** 已派单，等待工程师接单 */
    PENDING_ACCEPT(30, "待接单"),
    /** 工程师已接单，正在维修 */
    PROCESSING(40, "处理中"),
    /** 工程师提交维修结果，等待报修人验收 */
    PENDING_VERIFY(50, "待验收"),
    /** 验收通过，终态 */
    COMPLETED(60, "已完成"),
    /** 审核驳回，终态 */
    REJECTED(70, "已驳回"),
    /** 用户撤销，终态 */
    CANCELLED(80, "已取消"),
    /** 工程师退回或验收不通过，可被管理员重新派单 */
    RETURNED(90, "已退回");

    private final Integer code;
    private final String label;

    OrderStatus(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public Integer getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static OrderStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (OrderStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }

    public static String labelOf(Integer code) {
        OrderStatus status = of(code);
        return status == null ? "未知状态" : status.label;
    }

    public static boolean isValid(Integer code) {
        return of(code) != null;
    }

    /** 是否为终态（不可再流转） */
    public static boolean isFinal(Integer code) {
        return REJECTED.code.equals(code) || CANCELLED.code.equals(code) || COMPLETED.code.equals(code);
    }
}
