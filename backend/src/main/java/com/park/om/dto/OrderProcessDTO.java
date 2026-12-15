package com.park.om.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 提交维修结果
 */
@Data
public class OrderProcessDTO implements Serializable {

    @NotBlank(message = "故障原因不能为空")
    @Size(max = 500, message = "故障原因不能超过 500 字")
    private String faultCause;

    @Size(max = 1000, message = "诊断过程不能超过 1000 字")
    private String diagnoseDesc;

    @NotBlank(message = "维修措施不能为空")
    @Size(max = 1000, message = "维修措施不能超过 1000 字")
    private String repairAction;

    @Size(max = 500, message = "更换配件不能超过 500 字")
    private String replaceParts;

    @NotBlank(message = "处理结果不能为空")
    @Size(max = 1000, message = "处理结果不能超过 1000 字")
    private String finishDesc;

    @Size(max = 2000, message = "图片地址过长")
    private String finishImages;

    @Min(value = 1, message = "处理时长必须大于 0 分钟")
    private Integer repairDuration;
}
