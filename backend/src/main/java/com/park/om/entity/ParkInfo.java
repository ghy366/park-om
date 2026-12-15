package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 园区基本信息（单行档案）
 */
@Data
@TableName("park_info")
public class ParkInfo implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String parkCode;

    private String parkName;

    private String address;

    /** 占地面积（㎡） */
    private BigDecimal area;

    private String managerName;

    private String managerPhone;

    private String description;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
