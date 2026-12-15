package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单状态计数（统计查询用）
 */
@Data
public class OrderStatusCountVO implements Serializable {

    private Integer status;

    private Long total;
}
