package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 园区楼宇
 */
@Data
@TableName("park_building")
public class ParkBuilding implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String buildingCode;

    private String buildingName;

    /** 办公/研发/教学/宿舍/综合 */
    private String buildingType;

    /** 楼层数（随楼层增删自动维护） */
    private Integer floorsCount;

    private String address;

    private String managerName;

    private String managerPhone;

    private String description;

    /** 1正常 0停用 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @JsonIgnore
    @TableLogic
    private Integer deleted;
}
