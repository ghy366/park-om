package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 设备告警
 */
@Data
@TableName("device_alarm")
public class DeviceAlarm implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String alarmNo;

    private Long deviceId;

    private String deviceName;

    /** 1设备离线 2CPU过高 3内存过高 4接口异常 5丢包过高 6延迟过高 7温度过高 8电源异常 9设备故障 */
    private Integer alarmType;

    /** 1紧急 2严重 3警告 4提示 */
    private Integer alarmLevel;

    private String alarmTitle;

    private String alarmContent;

    private LocalDateTime alarmTime;

    /** 0未确认 1已确认 2处理中 3已恢复 4已关闭 */
    private Integer status;

    private Long handlerId;

    private String handlerName;

    private LocalDateTime handleTime;

    private String handleRemark;

    private Long orderId;

    private LocalDateTime createTime;

    private String deviceCode;
    private String deviceIp;
    private Long parkId;
    private Long buildingId;
    private String buildingName;
    /** 1模拟监控(MOCK) 2人工上报 3SNMP采集(预留) */
    private Integer alarmSource;
    private LocalDateTime firstTime;
    private LocalDateTime lastTime;
    private LocalDateTime recoverTime;
    private Long confirmUserId;
    private String confirmUserName;
    private LocalDateTime confirmTime;
    private Integer alarmCount;
    private Long ruleId;
    private String ruleName;
    private String metricKey;
    private BigDecimal metricValue;
    private String metricUnit;
    private String closeReason;
    /** 1 = 由 MOCK 模拟监控产生 */
    private Integer isMock;
    /** deviceId:ruleId:round，恢复/关闭后清空 */
    private String dedupKey;
    private String lastMetricJson;

    private LocalDateTime updateTime;
}
