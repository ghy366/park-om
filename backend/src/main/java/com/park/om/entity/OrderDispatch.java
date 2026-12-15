package com.park.om.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单派单记录（支持首次派单与转派）
 */
@Data
@TableName("order_dispatch")
public class OrderDispatch implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long dispatcherId;

    private String dispatcherName;

    private Long engineerId;

    private String engineerName;

    /** 1首次派单 2转派 */
    private Integer dispatchType;

    private String dispatchRemark;

    /** 0待接单 1已接单 2已拒绝 */
    private Integer acceptStatus;

    private LocalDateTime acceptTime;

    private String rejectReason;

    private LocalDateTime createTime;
}
