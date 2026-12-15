package com.park.om.vo;

import lombok.Data;

/**
 * 角色简要信息
 */
@Data
public class RoleVO {

    private Long id;

    private String roleCode;

    private String roleName;

    private String description;

    private Integer sort;

    private Integer status;
}
