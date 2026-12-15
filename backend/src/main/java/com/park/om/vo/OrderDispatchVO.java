package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 派单记录
 */
@Data
public class OrderDispatchVO implements Serializable {

    private Long id;

    private Long orderId;

    private Long dispatcherId;

    private String dispatcherName;

    private Long engineerId;

    private String engineerName;

    private Integer dispatchType;

    private String dispatchTypeLabel;

    private String dispatchRemark;

    private Integer acceptStatus;

    private String acceptStatusLabel;

    private LocalDateTime acceptTime;

    private String rejectReason;

    private LocalDateTime createTime;
}
