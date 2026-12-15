package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 设备列表 / 基本信息
 */
@Data
public class DeviceVO implements Serializable {

    private Long id;

    private String deviceCode;

    private String deviceName;

    private Long deviceTypeId;

    private String typeName;

    private String typeCode;

    private String brand;

    private String model;

    private String ipAddress;

    private String macAddress;

    private Long buildingId;

    private String buildingName;

    private Long floorId;

    private String floorName;

    private Long roomId;

    private String roomName;

    private String installPosition;

    private Integer status;

    private String statusName;

    private String firmware;

    private Integer portCount;

    private LocalDate purchaseDate;

    private LocalDate warrantyDate;

    private LocalDateTime lastCheckTime;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
