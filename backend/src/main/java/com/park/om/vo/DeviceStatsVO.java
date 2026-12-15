package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 设备状态统计
 */
@Data
public class DeviceStatsVO implements Serializable {

    private long total;

    private long online;

    private long offline;

    private long fault;

    private long maintenance;

    /** 在线率（%） */
    private java.math.BigDecimal onlineRate;

    /** 按设备类型统计：name / code / value */
    private List<Map<String, Object>> typeStats;

    /** 按楼宇统计：name / value */
    private List<Map<String, Object>> buildingStats;
}
