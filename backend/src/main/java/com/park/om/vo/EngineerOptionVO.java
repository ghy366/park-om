package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 可选工程师（派单下拉）
 * <p>
 * pendingCount 由工单表实时统计，不用 maintenance_staff 里的历史累计值，
 * 避免出现「页面显示空闲、实际手上压了 5 单」。
 */
@Data
public class EngineerOptionVO implements Serializable {

    private Long engineerId;

    private String engineerName;

    private String username;

    private String staffNo;

    private String staffLevel;

    /** 1空闲 2忙碌 3休假 0离职 */
    private Integer workStatus;

    private String skillTags;

    private String serviceArea;

    private BigDecimal avgScore;

    private Integer completedOrders;

    /** 当前待处理工单数（待接单 + 处理中） */
    private Long pendingCount;
}
