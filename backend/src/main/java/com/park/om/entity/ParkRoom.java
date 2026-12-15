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
 * 机房 / 弱电间
 */
@Data
@TableName("park_room")
public class ParkRoom implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long buildingId;

    private Long floorId;

    private String roomCode;

    private String roomName;

    /** 核心机房/楼层机房/弱电间/配线间 */
    private String roomType;

    private String location;

    private String managerName;

    private String managerPhone;

    private BigDecimal area;

    private BigDecimal temperature;

    private BigDecimal humidity;

    /** 1正常 0停用 */
    private Integer status;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @JsonIgnore
    @TableLogic
    private Integer deleted;
}
