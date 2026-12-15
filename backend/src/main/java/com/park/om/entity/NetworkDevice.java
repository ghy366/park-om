package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 网络设备
 */
@Data
@TableName("network_device")
public class NetworkDevice implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String deviceCode;

    private String deviceName;

    private Long deviceTypeId;

    private String brand;

    private String model;

    private String ipAddress;

    private String macAddress;

    private Long buildingId;

    private Long floorId;

    private Long roomId;

    private String installPosition;

    /** 0离线 1在线 2故障 3维护中 */
    private Integer status;

    private String firmware;

    private Integer portCount;

    private LocalDate purchaseDate;

    private LocalDate warrantyDate;

    private LocalDateTime lastCheckTime;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @JsonIgnore
    @TableLogic
    private Integer deleted;
}
