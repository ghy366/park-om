package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 楼宇新增 / 编辑
 */
@Data
@Schema(description = "楼宇信息")
public class BuildingDTO {

    @NotBlank(message = "楼宇编号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9-]{1,32}$", message = "楼宇编号只能包含字母、数字和中划线，最长 32 位")
    private String buildingCode;

    @NotBlank(message = "楼宇名称不能为空")
    @Size(max = 50, message = "楼宇名称不能超过 50 个字符")
    private String buildingName;

    @NotBlank(message = "楼宇类型不能为空")
    @Pattern(regexp = "^(办公|研发|教学|宿舍|综合)$", message = "楼宇类型只能为 办公/研发/教学/宿舍/综合")
    private String buildingType;

    @Size(max = 200, message = "楼宇地址不能超过 200 个字符")
    private String address;

    @Size(max = 50, message = "负责人姓名不能超过 50 个字符")
    private String managerName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "负责人电话格式不正确")
    private String managerPhone;

    @Size(max = 500, message = "楼宇说明不能超过 500 个字符")
    private String description;

    @NotNull(message = "楼宇状态不能为空")
    private Integer status;
}
