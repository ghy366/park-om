package com.park.om.vo;

import lombok.Data;
import com.park.om.entity.DeviceMetric;
import lombok.EqualsAndHashCode;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
public class AlarmDetailVO extends AlarmVO implements Serializable {
    private List<AlarmHistoryVO> histories;
    private List<DeviceMetric> metrics;
    private Map<String, Object> rule;
    private Map<String, Object> order;
}
