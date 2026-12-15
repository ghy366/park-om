package com.park.om.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单列表项（第三阶段用于验证数据范围，第五阶段扩展）
 */
@Data
public class OrderBriefVO {

    private Long id;

    private String orderNo;

    private String title;

    private Integer status;

    private Integer priority;

    private String reporterName;

    private String engineerName;

    private Long reporterId;

    private Long engineerId;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;
}
