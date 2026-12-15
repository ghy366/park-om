package com.park.om.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 登录用户信息（不含密码）
 */
@Data
public class UserInfoVO {

    private Long id;

    private String username;

    private String realName;

    private String avatar;

    private String deptName;

    private String phone;

    private String email;

    private Integer status;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private List<RoleVO> roles;

    /** 角色编码，如 ADMIN */
    private List<String> roleCodes;

    /** 角色名称，如 系统管理员 */
    private List<String> roleNames;

    /** 权限标识集合 */
    private Set<String> permissions;
}
