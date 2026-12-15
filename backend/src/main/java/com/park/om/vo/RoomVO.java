package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 机房列表项
 */
@Data
public class RoomVO implements Serializable {

    private Long id;

    private Long buildingId;

    private String buildingName;

    private Long floorId;

    private String floorName;

    private String roomCode;

    private String roomName;

    private String roomType;

    private String location;

    private String managerName;

    private String managerPhone;

    private BigDecimal area;

    private BigDecimal temperature;

    private BigDecimal humidity;

    private Integer status;

    private String remark;

    private long deviceCount;

    private LocalDateTime createTime;
}
