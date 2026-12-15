package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 园区基本信息 + 资源统计
 */
@Data
public class ParkInfoVO implements Serializable {

    private Long id;

    private String parkCode;

    private String parkName;

    private String address;

    private BigDecimal area;

    private String managerName;

    private String managerPhone;

    private String description;

    private LocalDateTime updateTime;

    /** 楼宇数 */
    private long buildingCount;

    /** 楼层数 */
    private long floorCount;

    /** 机房数 */
    private long roomCount;

    /** 设备总数 */
    private long deviceCount;

    /** 在线设备数 */
    private long onlineCount;

    /** 设备在线率（%） */
    private BigDecimal onlineRate;
}
