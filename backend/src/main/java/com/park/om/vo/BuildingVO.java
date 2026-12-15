package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 楼宇列表项（含资源统计）
 */
@Data
public class BuildingVO implements Serializable {

    private Long id;

    private String buildingCode;

    private String buildingName;

    private String buildingType;

    private Integer floorsCount;

    private String address;

    private String managerName;

    private String managerPhone;

    private String description;

    private Integer status;

    private long floorCount;

    private long roomCount;

    private long deviceCount;

    private long onlineCount;

    private LocalDateTime createTime;
}
