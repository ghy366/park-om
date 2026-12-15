package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备告警记录
 */
@Data
public class DeviceAlarmVO implements Serializable {

    private Long id;

    private String alarmNo;

    private Integer alarmType;

    private String alarmTypeName;

    private Integer alarmLevel;

    private String alarmLevelName;

    private String alarmTitle;

    private String alarmContent;

    private LocalDateTime alarmTime;

    private Integer status;

    private String statusName;

    private String handlerName;

    private LocalDateTime handleTime;

    private String handleRemark;

    private Long orderId;
}
