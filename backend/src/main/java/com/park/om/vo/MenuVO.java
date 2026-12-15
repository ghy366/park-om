package com.park.om.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 动态菜单节点
 */
@Data
public class MenuVO {

    private Long id;

    private Long parentId;

    /** 菜单名称 */
    private String name;

    /** 路由地址，目录为空 */
    private String path;

    /** 前端组件路径，如 system/user */
    private String component;

    private String icon;

    /** 权限标识，目录为空 */
    private String permCode;

    /** 1目录 2菜单 */
    private Integer type;

    private Integer sort;

    private List<MenuVO> children = new ArrayList<>();
}
