package com.park.om.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 网络设备分页查询条件
 */
@Data
@Schema(description = "设备查询条件")
public class DeviceQueryDTO {

    @Min(value = 1, message = "页码不能小于 1")
    private Long page = 1L;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页最多 100 条")
    private Long size = 10L;

    /** 设备编号 / 名称 模糊搜索 */
    private String keyword;

    /** IP 地址模糊搜索 */
    private String ip;

    private Long deviceTypeId;

    /** 0离线 1在线 2故障 3维护中 */
    private Integer status;

    private Long buildingId;

    private Long floorId;

    private Long roomId;
}
