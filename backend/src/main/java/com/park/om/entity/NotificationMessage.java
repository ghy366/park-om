package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 通知消息：数据库是可靠来源，WebSocket 只做实时提醒 */
@Data
@TableName("notification_message")
public class NotificationMessage implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String notifyType;
    private String title;
    private String content;
    private Long alarmId;
    private Long orderId;
    private Integer isRead;
    private LocalDateTime readTime;
    private Integer isMock;
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;
}
