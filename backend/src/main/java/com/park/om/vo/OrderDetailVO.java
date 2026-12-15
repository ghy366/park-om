package com.park.om.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单详情
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OrderDetailVO extends OrderVO implements Serializable {

    private String faultDesc;

    private LocalDateTime faultTime;

    /** 报修现场图片（维修前） */
    private List<String> faultImageList;

    private Long auditUserId;

    private String auditUserName;

    private LocalDateTime auditTime;

    private String auditRemark;

    private Long dispatchUserId;

    private String dispatchUserName;

    private LocalDateTime dispatchTime;

    private String dispatchRemark;

    private String faultCause;

    private String diagnoseDesc;

    private String repairAction;

    private String replaceParts;

    private Integer repairDuration;

    private String finishDesc;

    /** 维修后图片 */
    private List<String> finishImageList;

    private LocalDateTime verifyTime;

    private String verifyRemark;

    /** 完整流转时间轴 */
    private List<OrderProcessVO> processes;

    /** 派单记录（含转派历史） */
    private List<OrderDispatchVO> dispatches;

    /** 评价信息 */
    private OrderEvaluationVO evaluation;
}
