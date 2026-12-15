package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class NotificationVO implements Serializable {
    private Long id;
    private Long userId;
    private String notifyType;
    private String typeLabel;
    private String title;
    private String content;
    private Long alarmId;
    private Long orderId;
    private Integer isRead;
    private LocalDateTime readTime;
    private Integer isMock;
    private LocalDateTime createTime;
}
