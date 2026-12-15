package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统权限（目录 / 菜单 / 按钮）
 */
@Data
@TableName("sys_permission")
public class SysPermission implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父级ID，0 为顶级 */
    private Long parentId;

    private String permName;

    /** 权限标识，如 system:user:list */
    private String permCode;

    /** 类型：1目录 2菜单 3按钮 */
    private Integer permType;

    /** 前端路由地址 */
    private String path;

    /** 前端组件路径 */
    private String component;

    private String icon;

    private Integer sort;

    /** 是否在菜单显示：1是 0否 */
    private Integer visible;

    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
