package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 园区楼层
 */
@Data
@TableName("park_floor")
public class ParkFloor implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long buildingId;

    /** 楼层号，负数表示地下 */
    private Integer floorNo;

    private String floorName;

    private BigDecimal area;

    /** 办公/实验/机房/会议/公共 */
    private String usageType;

    private String description;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @JsonIgnore
    @TableLogic
    private Integer deleted;
}
