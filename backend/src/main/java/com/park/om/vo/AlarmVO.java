package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AlarmVO implements Serializable {
    private Long id;
    private String alarmNo;
    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private String deviceIp;
    private Long parkId;
    private Long buildingId;
    private String buildingName;
    private Integer alarmType;
    private Integer alarmLevel;
    private String alarmTitle;
    private String alarmContent;
    private Integer alarmSource;
    private Integer status;
    private LocalDateTime alarmTime;
    private LocalDateTime firstTime;
    private LocalDateTime lastTime;
    private LocalDateTime recoverTime;
    private Long confirmUserId;
    private String confirmUserName;
    private LocalDateTime confirmTime;
    private Long orderId;
    private Integer alarmCount;
    private Long ruleId;
    private String ruleName;
    private String metricKey;
    private BigDecimal metricValue;
    private String metricUnit;
    private String closeReason;
    private Integer isMock;
    private String lastMetricJson;
    private LocalDateTime createTime;

    private String levelLabel;
    private String statusLabel;
    private String typeLabel;
    private String sourceLabel;
    private String levelTone;
    private String orderNo;
    private Integer orderStatus;
    private String orderStatusLabel;
    /** 是否可确认 / 关闭 / 转工单（后端按状态计算，前端只渲染） */
    private Boolean canConfirm;
    private Boolean canClose;
    private Boolean canCreateOrder;
}
