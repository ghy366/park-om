package com.park.om.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 工单审核
 */
@Data
public class OrderAuditDTO implements Serializable {

    @NotNull(message = "请选择审核结果")
    private Boolean pass;

    /** 审核意见，驳回时必填（服务层校验） */
    @Size(max = 500, message = "审核意见不能超过 500 字")
    private String remark;
}
