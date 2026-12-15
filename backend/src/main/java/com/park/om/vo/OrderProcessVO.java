package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单流转记录
 */
@Data
public class OrderProcessVO implements Serializable {

    private Long id;

    /** 1提交 2审核通过 3驳回 4派单 5接单 6处理 7完成 8验收 9评价 10退回 11取消 */
    private Integer processType;

    private String processTypeLabel;

    private Long operatorId;

    private String operatorName;

    private String operatorRole;

    private String operatorRoleLabel;

    private String content;

    private Integer oldStatus;

    private String oldStatusLabel;

    private Integer newStatus;

    private String newStatusLabel;

    private Integer costMinutes;

    private LocalDateTime createTime;
}
