package com.park.om.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重置密码请求（不填则重置为默认密码 123456）
 */
@Data
public class ResetPasswordDTO {

    @Size(min = 6, max = 20, message = "密码长度需为 6-20 位")
    private String newPassword;
}
