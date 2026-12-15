package com.park.om.vo;

import lombok.Data;

import java.util.List;

/**
 * 当前登录用户的完整上下文：用户信息 + 菜单 + 权限
 */
@Data
public class AuthInfoVO {

    private UserInfoVO userInfo;

    /** 当前用户有权访问的菜单（侧边栏） */
    private List<MenuVO> menus;

    /** 全量路由表（仅用于前端注册路由，进入页面前由守卫校验权限） */
    private List<MenuVO> routes;
}
