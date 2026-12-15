package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 园区资源树节点
 * type: park / building / floor / room
 */
@Data
public class ResourceTreeVO implements Serializable {

    private String id;

    private String type;

    private String name;

    private String code;

    /** 附加说明：类型、在线率、设备数等 */
    private String extra;

    /** 该节点下设备数量 */
    private long deviceCount;

    private java.util.List<ResourceTreeVO> children;
}
