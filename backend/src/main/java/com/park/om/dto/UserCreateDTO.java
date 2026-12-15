package com.park.om.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 新增用户请求
 */
@Data
public class UserCreateDTO {

    @NotBlank(message = "请输入登录账号")
    @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]{2,19}$", message = "账号需以字母开头，3-20 位字母、数字或下划线")
    private String username;

    /** 不填则使用默认密码 123456 */
    @Size(min = 6, max = 20, message = "密码长度需为 6-20 位")
    private String password;

    @NotBlank(message = "请输入真实姓名")
    @Size(max = 50, message = "姓名长度不能超过 50 个字符")
    private String realName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    private String email;

    private String deptName;

    /** 1启用 0禁用 */
    private Integer status = 1;

    private String remark;

    @NotEmpty(message = "请至少选择一个角色")
    private List<Long> roleIds;
}
