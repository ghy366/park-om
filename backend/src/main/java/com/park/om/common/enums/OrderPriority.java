package com.park.om.common.enums;

/**
 * 工单优先级
 */
public enum OrderPriority {

    URGENT(1, "紧急"),
    HIGH(2, "高"),
    NORMAL(3, "普通"),
    LOW(4, "低");

    private final Integer code;
    private final String label;

    OrderPriority(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public Integer getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static OrderPriority of(Integer code) {
        if (code == null) {
            return null;
        }
        for (OrderPriority priority : values()) {
            if (priority.code.equals(code)) {
                return priority;
            }
        }
        return null;
    }

    public static String labelOf(Integer code) {
        OrderPriority priority = of(code);
        return priority == null ? "普通" : priority.label;
    }

    public static boolean isValid(Integer code) {
        return of(code) != null;
    }
}
