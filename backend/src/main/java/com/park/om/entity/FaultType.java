package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 故障类型字典
 */
@Data
@TableName("fault_type")
public class FaultType implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String typeCode;

    private String typeName;

    private String icon;

    private String description;

    private Integer sort;

    /** 1启用 0禁用 */
    private Integer status;

    private LocalDateTime createTime;
}
