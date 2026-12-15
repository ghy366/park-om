package com.park.om.vo;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class AlarmHistoryVO implements Serializable {
    private Long id;
    private Integer actionType;
    private String actionLabel;
    private Integer oldStatus;
    private Integer newStatus;
    private String operatorName;
    private String content;
    private Integer isMock;
    private LocalDateTime createTime;
}
