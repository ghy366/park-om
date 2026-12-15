package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 运维工单（第三阶段仅用于数据范围校验，完整业务在第五阶段实现）
 */
@Data
@TableName("maintenance_order")
public class MaintenanceOrder implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private String title;

    private Long faultTypeId;

    private String faultDesc;

    /** 故障发生时间 */
    private LocalDateTime faultTime;

    private String faultImages;

    private Long buildingId;

    private Long floorId;

    private Long roomId;

    private Long deviceId;
    /** 来源告警ID，告警转工单时写入；用户报修为 NULL */
    private Long alarmId;

    /** 1紧急 2高 3普通 4低 */
    private Integer priority;

    /** 10待审核 20待派单 30待接单 40处理中 50待验收 60已完成 70已驳回 80已取消 90已退回 */
    private Integer status;

    private Integer source;

    private Long reporterId;

    private String reporterName;

    private String reporterPhone;

    private Long auditUserId;

    private LocalDateTime auditTime;

    private String auditRemark;

    private Long dispatchUserId;

    private LocalDateTime dispatchTime;

    private Long engineerId;

    private String engineerName;

    private LocalDateTime acceptTime;

    private LocalDateTime finishTime;

    /** 故障原因（工程师填写） */
    private String faultCause;

    /** 故障诊断过程 */
    private String diagnoseDesc;

    /** 维修措施 */
    private String repairAction;

    /** 更换配件 */
    private String replaceParts;

    /** 实际处理时长（分钟） */
    private Integer repairDuration;

    /** 处理结果说明 */
    private String finishDesc;

    private String finishImages;

    private LocalDateTime verifyTime;

    private String verifyRemark;

    /** 处理完成期限（SLA 处理时限） */
    private LocalDateTime expectTime;

    /** 响应期限（派单后应接单时间） */
    private LocalDateTime respondDeadline;

    /** SLA 通知阶段：0未通知 1即将逾期 2刚逾期 3逾期30分钟 4逾期2小时 */
    private Integer slaNotifyStage;

    /** 自动改派次数 */
    private Integer reassignCount;

    /** 最后一次自动改派时间 */
    private LocalDateTime lastReassignTime;

    private Integer evaluated;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
