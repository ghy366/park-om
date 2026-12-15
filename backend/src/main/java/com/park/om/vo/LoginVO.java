package com.park.om.vo;

import lombok.Data;

import java.util.List;

/**
 * 登录成功返回
 */
@Data
public class LoginVO {

    private String token;

    private String tokenType = "Bearer";

    /** Token 有效期（秒） */
    private Long expiresIn;

    private Boolean rememberMe;

    private UserInfoVO userInfo;

    /** 动态菜单树 */
    private List<MenuVO> menus;
}
