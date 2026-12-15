package com.park.om.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 角色新增/编辑参数
 */
@Data
public class RoleSaveDTO {

    /** 角色编码，大写字母/下划线 */
    @NotBlank(message = "角色编码不能为空")
    @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,31}$", message = "角色编码须为大写字母开头，仅含大写字母/数字/下划线")
    private String roleCode;

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 32, message = "角色名称最长 32 位")
    private String roleName;

    @Size(max = 200, message = "描述最长 200 位")
    private String description;

    private Integer sort;

    /** 1启用 0禁用 */
    private Integer status;
}
