package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备关联工单 / 维修历史
 */
@Data
public class DeviceOrderVO implements Serializable {

    private Long id;

    private String orderNo;

    private String title;

    private Integer status;

    private String statusName;

    private Integer priority;

    private String priorityName;

    private String reporterName;

    private String engineerName;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;

    private String finishDesc;
}
