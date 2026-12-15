package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单评价（order_id 唯一索引，保证一单只能评一次）
 */
@Data
@TableName("order_evaluation")
public class OrderEvaluation implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long userId;

    private String userName;

    /** 综合评分 1-5 */
    private Integer score;

    /** 服务态度 1-5 */
    private Integer attitudeScore;

    /** 响应速度 1-5 */
    private Integer speedScore;

    /** 维修质量 1-5 */
    private Integer qualityScore;

    private String content;

    private String replyContent;

    private LocalDateTime replyTime;

    private LocalDateTime createTime;
}
