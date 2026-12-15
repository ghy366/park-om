package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 运维人员档案（工程师技能、等级、工作量）
 */
@Data
@TableName("maintenance_staff")
public class MaintenanceStaff implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String staffNo;

    private String skillTags;

    private String serviceArea;

    /** 初级/中级/高级/专家 */
    private String staffLevel;

    /** 1空闲 2忙碌 3休假 0离职 */
    private Integer workStatus;

    private LocalDate joinDate;

    private Integer totalOrders;

    private Integer completedOrders;

    private BigDecimal avgScore;

    private Integer avgDuration;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;
}
