package com.park.om.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 分配角色请求
 */
@Data
public class AssignRoleDTO {

    @NotNull(message = "角色列表不能为空")
    @Size(min = 1, message = "请至少选择一个角色")
    private List<Long> roleIds;
}
