package com.park.om.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 用户分页查询条件
 */
@Data
public class UserQueryDTO {

    @Min(value = 1, message = "页码不能小于 1")
    private long page = 1;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页最多 100 条")
    private long size = 10;

    /** 账号 / 姓名 / 手机号 模糊搜索 */
    private String keyword;

    /** 1启用 0禁用 */
    private Integer status;

    /** 按角色筛选 */
    private Long roleId;

    private String deptName;
}
