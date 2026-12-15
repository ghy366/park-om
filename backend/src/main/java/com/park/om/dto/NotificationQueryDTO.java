package com.park.om.dto;

import lombok.Data;
import java.io.Serializable;

@Data
public class NotificationQueryDTO implements Serializable {
    private Long page = 1L;
    private Long size = 10L;
    /** NEW_ALARM / URGENT_ALARM / ALARM_RECOVER / ORDER_* / SYSTEM */
    private String notifyType;
    /** 0未读 1已读 */
    private Integer isRead;
    private String keyword;
}
