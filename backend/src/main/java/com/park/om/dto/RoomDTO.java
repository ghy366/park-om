package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 机房新增 / 编辑
 */
@Data
@Schema(description = "机房信息")
public class RoomDTO {

    @NotNull(message = "请选择所属楼宇")
    private Long buildingId;

    @NotNull(message = "请选择所属楼层")
    private Long floorId;

    @NotBlank(message = "机房编号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{1,32}$", message = "机房编号只能包含字母、数字和中划线，最长 32 位")
    private String roomCode;

    @NotBlank(message = "机房名称不能为空")
    @Size(max = 50, message = "机房名称不能超过 50 个字符")
    private String roomName;

    @NotBlank(message = "机房类型不能为空")
    @Pattern(regexp = "^(核心机房|楼层机房|弱电间|配线间)$", message = "机房类型只能为 核心机房/楼层机房/弱电间/配线间")
    private String roomType;

    @Size(max = 120, message = "机房位置不能超过 120 个字符")
    private String location;

    @Size(max = 50, message = "负责人姓名不能超过 50 个字符")
    private String managerName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "负责人电话格式不正确")
    private String managerPhone;

    private BigDecimal area;

    @DecimalMin(value = "-20.0", message = "温度不合理")
    @DecimalMax(value = "80.0", message = "温度不合理")
    private BigDecimal temperature;

    @DecimalMin(value = "0.0", message = "湿度不合理")
    @DecimalMax(value = "100.0", message = "湿度不合理")
    private BigDecimal humidity;

    @NotNull(message = "机房状态不能为空")
    private Integer status;

    @Size(max = 200, message = "备注不能超过 200 个字符")
    private String remark;
}
