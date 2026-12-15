package com.park.om.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 日志分页查询条件
 */
@Data
public class LogQueryDTO {

    @Min(value = 1, message = "页码不能小于 1")
    private long page = 1;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页最多 100 条")
    private long size = 20;

    /** 模块名称精确筛选，如：用户管理 */
    private String module;

    /** 操作人账号/姓名模糊搜索 */
    private String keyword;

    /** 1成功 0失败 */
    private Integer status;

    /** 起始日期 yyyy-MM-dd（含当天） */
    private String startDate;

    /** 结束日期 yyyy-MM-dd（含当天） */
    private String endDate;
}
