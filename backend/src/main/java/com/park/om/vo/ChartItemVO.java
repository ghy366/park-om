package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;

/** ECharts 通用数据项 */
@Data
public class ChartItemVO implements Serializable {
    private String name;
    private Long value;
    private String extra;

    public ChartItemVO() {}
    public ChartItemVO(String name, Long value) { this.name = name; this.value = value; }
}
