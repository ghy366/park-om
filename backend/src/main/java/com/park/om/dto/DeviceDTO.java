package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 网络设备新增 / 编辑
 */
@Data
@Schema(description = "网络设备信息")
public class DeviceDTO {

    @NotBlank(message = "设备编号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{2,32}$", message = "设备编号只能包含字母、数字和中划线，2-32 位")
    private String deviceCode;

    @NotBlank(message = "设备名称不能为空")
    @Size(max = 80, message = "设备名称不能超过 80 个字符")
    private String deviceName;

    @NotNull(message = "请选择设备类型")
    private Long deviceTypeId;

    @Size(max = 50, message = "厂商不能超过 50 个字符")
    private String brand;

    @Size(max = 80, message = "型号不能超过 80 个字符")
    private String model;

    @NotBlank(message = "IP 地址不能为空")
    @Pattern(regexp = "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$",
            message = "IP 地址格式不正确")
    private String ipAddress;

    @Pattern(regexp = "^$|^([0-9A-Fa-f]{2}[-:]){5}[0-9A-Fa-f]{2}$", message = "MAC 地址格式不正确，示例 00-1A-2B-3C-4D-5E")
    private String macAddress;

    @NotNull(message = "请选择所属楼宇")
    private Long buildingId;

    @NotNull(message = "请选择所属楼层")
    private Long floorId;

    private Long roomId;

    @Size(max = 100, message = "安装位置不能超过 100 个字符")
    private String installPosition;

    @NotNull(message = "请选择设备状态")
    @Min(value = 0, message = "设备状态不正确")
    @Max(value = 3, message = "设备状态不正确")
    private Integer status;

    @Size(max = 50, message = "固件版本不能超过 50 个字符")
    private String firmware;

    @Min(value = 1, message = "端口数必须大于 0")
    @Max(value = 1024, message = "端口数不合理")
    private Integer portCount;

    private LocalDate purchaseDate;

    private LocalDate warrantyDate;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
