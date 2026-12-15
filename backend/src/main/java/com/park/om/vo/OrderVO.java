package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单列表项
 */
@Data
public class OrderVO implements Serializable {

    private Long id;

    private String orderNo;

    private String title;

    private Long faultTypeId;

    private String faultTypeName;

    /** 来源告警ID（第六阶段，用户报修为 NULL） */
    private Long alarmId;

    private Long deviceId;

    private String deviceName;

    private String deviceCode;

    private String deviceIp;

    private Long buildingId;

    private String buildingName;

    private Long floorId;

    private String floorName;

    private Long roomId;

    private String roomName;

    private Integer priority;

    private String priorityLabel;

    private Integer status;

    private String statusLabel;

    private Long reporterId;

    private String reporterName;

    private String reporterPhone;

    private Long engineerId;

    private String engineerName;

    private Integer source;

    private Integer evaluated;

    private LocalDateTime expectTime;

    /** 响应期限：派单后应接单时间 */
    private LocalDateTime respondDeadline;

    /** 自动改派次数 */
    private Integer reassignCount;

    private LocalDateTime createTime;

    private LocalDateTime acceptTime;

    private LocalDateTime finishTime;

    /** 是否已超过处理期限（仅未完结工单有意义） */
    private Boolean overdue;

    /** 当前用户对该工单可执行的操作，由服务端计算 */
    private List<String> actions;
}
