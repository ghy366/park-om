package com.park.om.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 管理员测试触发：用确定性 MOCK 指标驱动规则引擎，
 * 便于测试「连续异常才告警 / 正常不告警 / 恢复后再次异常」。
 * 全部数据带 MOCK 标记，不代表真实采集。
 */
@Data
public class TestTriggerDTO implements Serializable {
    @NotNull(message = "设备ID不能为空")
    private Long deviceId;
    /** 不填则取全部启用规则 */
    private Long ruleId;
    /** 覆盖指标值；ONLINE 用 0/1，其余用实际数值 */
    private BigDecimal value;
    @Min(value = 1, message = "检测次数至少 1 次")
    @Max(value = 20, message = "检测次数最多 20 次")
    private Integer cycles = 3;
    /** true = 注入正常值用于验证恢复 */
    private Boolean recover = false;
    /** 测试批次标识，便于清理与核对 */
    private String bizKey;
}
