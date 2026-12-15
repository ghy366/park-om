package com.park.om.dto;

import lombok.Data;
import java.io.Serializable;

/** 告警分页查询（前端不传数据范围，范围由后端按角色决定） */
@Data
public class AlarmQueryDTO implements Serializable {
    private Long page = 1L;
    private Long size = 10L;
    private Integer level;
    private Integer status;
    private Long deviceId;
    private Long buildingId;
    private Integer alarmType;
    private Integer alarmSource;
    private Integer isMock;
    private String keyword;
    /** yyyy-MM-dd HH:mm:ss */
    private String startDate;
    private String endDate;
    /** first_time | last_time | alarm_level | alarm_count */
    private String orderBy = "first_time";
    /** asc | desc */
    private String sortOrder = "desc";
}
