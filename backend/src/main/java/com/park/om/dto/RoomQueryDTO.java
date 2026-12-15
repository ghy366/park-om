package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 机房分页查询条件
 */
@Data
@Schema(description = "机房查询条件")
public class RoomQueryDTO {

    @Min(value = 1, message = "页码不能小于 1")
    private Long page = 1L;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页最多 100 条")
    private Long size = 10L;

    private Long buildingId;

    private Long floorId;

    private String roomType;

    private Integer status;

    /** 编号 / 名称 / 负责人 模糊搜索 */
    private String keyword;
}
