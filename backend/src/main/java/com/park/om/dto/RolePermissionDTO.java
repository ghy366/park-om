package com.park.om.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 角色权限分配参数
 */
@Data
public class RolePermissionDTO {

    @NotNull(message = "角色ID不能为空")
    private Long roleId;

    /** 全量权限ID列表（覆盖式保存） */
    private List<Long> permissionIds;
}
