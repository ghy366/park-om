package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 报修时可选设备（带位置信息，便于用户确认是哪台设备）
 */
@Data
public class OrderDeviceOptionVO implements Serializable {

    private Long id;

    private String deviceCode;

    private String deviceName;

    private String ipAddress;

    private Integer status;

    private String buildingName;

    private String floorName;

    private String roomName;
}
