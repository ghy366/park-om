package com.park.om.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单分页查询条件
 */
@Data
public class OrderQueryDTO implements Serializable {

    private long page = 1;

    private long size = 10;

    /** 状态，null 表示全部 */
    private Integer status;

    /** 多状态筛选，逗号分隔（如 10,20） */
    private String statuses;

    /** 工单号 / 标题 模糊搜索 */
    private String keyword;

    private Integer priority;

    private Long faultTypeId;

    private Long buildingId;

    private Long engineerId;

    /** 仅看我的：create=我报修的 accept=派给我的 */
    private String scope;

    /** 开始日期 yyyy-MM-dd */
    private String startDate;

    /** 结束日期 yyyy-MM-dd */
    private String endDate;

    /** 仅看已逾期 */
    private Boolean overdue;
}
