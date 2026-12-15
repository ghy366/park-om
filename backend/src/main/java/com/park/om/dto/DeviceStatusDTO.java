package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 设备状态变更
 */
@Data
@Schema(description = "设备状态变更")
public class DeviceStatusDTO {

    @NotNull(message = "请选择设备状态")
    @Min(value = 0, message = "设备状态不正确")
    @Max(value = 3, message = "设备状态不正确")
    private Integer status;

    @Size(max = 200, message = "变更原因不能超过 200 个字符")
    private String reason;
}
