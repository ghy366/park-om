package com.park.om.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 退回工单（工程师退回 / 用户验收不通过通用）
 */
@Data
public class OrderReturnDTO implements Serializable {

    @NotBlank(message = "退回原因不能为空")
    @Size(max = 500, message = "退回原因不能超过 500 字")
    private String reason;
}
