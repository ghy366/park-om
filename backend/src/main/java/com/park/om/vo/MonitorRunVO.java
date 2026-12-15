package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** 一次监控检测的执行摘要 */
@Data
public class MonitorRunVO implements Serializable {
    private String batch;
    private String collector;
    private Boolean mock = true;
    private Integer deviceCount = 0;
    private Integer ruleCount = 0;
    private Integer triggered = 0;
    private Integer merged = 0;
    private Integer recovered = 0;
    private Integer failed = 0;
    private List<String> logs = new ArrayList<>();
    private String runTime;
}
