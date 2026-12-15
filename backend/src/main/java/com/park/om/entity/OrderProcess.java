package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单流转记录（每次状态变更留痕）
 */
@Data
@TableName("order_process")
public class OrderProcess implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** 1提交 2审核通过 3驳回 4派单 5接单 6处理 7完成 8验收 9评价 10退回 11取消 */
    private Integer processType;

    private Long operatorId;

    private String operatorName;

    private String operatorRole;

    private String content;

    private String images;

    private Integer oldStatus;

    private Integer newStatus;

    /** 本环节耗时（分钟） */
    private Integer costMinutes;

    private LocalDateTime createTime;
}
