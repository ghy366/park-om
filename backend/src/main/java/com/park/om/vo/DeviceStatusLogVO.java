package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备状态变更记录
 */
@Data
public class DeviceStatusLogVO implements Serializable {

    private Long id;

    private Integer oldStatus;

    private String oldStatusName;

    private Integer newStatus;

    private String newStatusName;

    private String changeReason;

    private Integer source;

    private String sourceName;

    private String operatorName;

    private LocalDateTime changeTime;
}
