package com.park.om.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户验收
 */
@Data
public class OrderVerifyDTO implements Serializable {

    @NotNull(message = "请选择验收结果")
    private Boolean pass;

    /** 验收意见，不通过时必填（服务层校验） */
    @Size(max = 500, message = "验收意见不能超过 500 字")
    private String remark;
}
