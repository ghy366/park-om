package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 园区基本信息编辑
 */
@Data
@Schema(description = "园区基本信息")
public class ParkInfoDTO {

    @NotBlank(message = "园区名称不能为空")
    @Size(max = 80, message = "园区名称不能超过 80 个字符")
    private String parkName;

    @Size(max = 200, message = "园区地址不能超过 200 个字符")
    private String address;

    private BigDecimal area;

    @Size(max = 50, message = "负责人姓名不能超过 50 个字符")
    private String managerName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "负责人电话格式不正确")
    private String managerPhone;

    @Size(max = 1000, message = "园区简介不能超过 1000 个字符")
    private String description;
}
