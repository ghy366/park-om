package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 通用下拉选项
 */
@Data
public class OptionVO implements Serializable {

    private Long id;

    private String label;

    private String code;

    /** 上级ID，用于级联下拉（楼层→楼宇、机房→楼层） */
    private Long parentId;

    private String extra;

    private Integer status;

    public OptionVO() {
    }

    public OptionVO(Long id, String label, String code, Long parentId) {
        this.id = id;
        this.label = label;
        this.code = code;
        this.parentId = parentId;
    }
}
