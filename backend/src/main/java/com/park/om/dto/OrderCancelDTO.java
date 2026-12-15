package com.park.om.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 撤销工单
 */
@Data
public class OrderCancelDTO implements Serializable {

    @Size(max = 200, message = "撤销原因不能超过 200 字")
    private String reason;
}
