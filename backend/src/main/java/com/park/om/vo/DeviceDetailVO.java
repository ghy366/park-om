package com.park.om.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 设备详情：基本信息 + 关联工单 + 告警 + 维修历史 + 状态变更
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DeviceDetailVO extends DeviceVO {

    private List<DeviceOrderVO> orders;

    private List<DeviceAlarmVO> alarms;

    private List<DeviceOrderVO> repairHistory;

    private List<DeviceStatusLogVO> statusLogs;
}
