package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单评价
 */
@Data
public class OrderEvaluationVO implements Serializable {

    private Long id;

    private Long orderId;

    private Long userId;

    private String userName;

    private Integer score;

    private Integer qualityScore;

    private Integer speedScore;

    private Integer attitudeScore;

    private String content;

    private String replyContent;

    private LocalDateTime replyTime;

    private LocalDateTime createTime;
}
