package com.park.om.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.io.Serializable;

@Data
public class AlarmCloseDTO implements Serializable {
    @NotBlank(message = "关闭原因不能为空")
    @Size(max = 500, message = "关闭原因不能超过 500 字")
    private String reason;
}
