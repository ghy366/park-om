package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备状态变更历史
 */
@Data
@TableName("device_status_log")
public class DeviceStatusLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long deviceId;

    private String deviceCode;

    private Integer oldStatus;

    private Integer newStatus;

    private String changeReason;

    /** 1人工变更 2告警联动 3系统检测 */
    private Integer source;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime changeTime;
}
