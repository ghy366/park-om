package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单总览统计
 */
@Data
public class OrderStatsVO implements Serializable {

    private long total;

    private long pendingAudit;

    private long pendingDispatch;

    private long pendingAccept;

    private long processing;

    private long pendingVerify;

    private long completed;

    /** 驳回 + 取消 */
    private long closed;

    private long rejected;

    private long cancelled;

    private long returned;

    /** 今日新增 */
    private long todayCount;

    /** 已逾期（待接单超过响应期限，或处理中/待验收超过处理期限） */
    private long overdueCount;

    /** 即将逾期（距 SLA 期限不足预警提前量） */
    private long slaWarningCount;

    /** 自动改派过的工单数 */
    private long autoReassignCount;

    /** 已完成工单平均评分，无评价时为 0 */
    private double avgScore;
}
