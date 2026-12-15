package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 楼层新增 / 编辑
 */
@Data
@Schema(description = "楼层信息")
public class FloorDTO {

    @NotNull(message = "请选择所属楼宇")
    private Long buildingId;

    @NotNull(message = "楼层号不能为空")
    @Min(value = -10, message = "楼层号不能小于 -10")
    @Max(value = 200, message = "楼层号不能大于 200")
    private Integer floorNo;

    @NotBlank(message = "楼层名称不能为空")
    @Size(max = 50, message = "楼层名称不能超过 50 个字符")
    private String floorName;

    private BigDecimal area;

    @Pattern(regexp = "^$|^(办公|实验|机房|会议|公共)$", message = "用途只能为 办公/实验/机房/会议/公共")
    private String usageType;

    @Size(max = 200, message = "说明不能超过 200 个字符")
    private String description;
}
