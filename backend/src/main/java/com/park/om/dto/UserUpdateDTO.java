package com.park.om.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 编辑用户请求（账号不可修改）
 */
@Data
public class UserUpdateDTO {

    @NotBlank(message = "请输入真实姓名")
    @Size(max = 50, message = "姓名长度不能超过 50 个字符")
    private String realName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    private String email;

    private String deptName;

    private Integer status;

    private String remark;

    /** 为空表示不修改角色 */
    private List<Long> roleIds;
}
