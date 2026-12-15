package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 故障类型下拉项
 */
@Data
public class FaultTypeVO implements Serializable {

    private Long id;

    private String typeCode;

    private String typeName;

    private String icon;

    private String description;

    private Integer sort;
}
