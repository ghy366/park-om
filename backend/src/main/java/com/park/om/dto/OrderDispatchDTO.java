package com.park.om.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 派单
 */
@Data
public class OrderDispatchDTO implements Serializable {

    @NotNull(message = "请选择处理工程师")
    private Long engineerId;

    @NotNull(message = "请选择优先级")
    @Min(value = 1, message = "优先级取值 1-4")
    @Max(value = 4, message = "优先级取值 1-4")
    private Integer priority;

    /** 处理期限 */
    private LocalDateTime expectTime;

    @Size(max = 500, message = "派单说明不能超过 500 字")
    private String remark;
}
