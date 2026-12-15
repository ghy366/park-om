package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 楼层列表项
 */
@Data
public class FloorVO implements Serializable {

    private Long id;

    private Long buildingId;

    private String buildingName;

    private Integer floorNo;

    private String floorName;

    private BigDecimal area;

    private String usageType;

    private String description;

    private long roomCount;

    private long deviceCount;

    private LocalDateTime createTime;
}
