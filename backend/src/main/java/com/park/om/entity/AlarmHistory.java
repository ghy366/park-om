package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 告警处理时间轴 */
@Data
@TableName("alarm_history")
public class AlarmHistory implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long alarmId;
    /** 1触发 2重复合并 3确认 4恢复 5关闭 6转工单 7人工上报 8规则停用 */
    private Integer actionType;
    private Integer oldStatus;
    private Integer newStatus;
    private Long operatorId;
    private String operatorName;
    private String content;
    private Integer isMock;
    private String bizKey;
    private LocalDateTime createTime;
}
