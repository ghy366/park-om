package com.park.om.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 系统配置修改参数
 */
@Data
public class ConfigUpdateDTO {

    @NotNull(message = "配置ID不能为空")
    private Long id;

    @NotNull(message = "配置值不能为空")
    @Size(max = 500, message = "配置值最长 500 位")
    private String value;
}
