package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.OrderProcess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单流转记录 Mapper
 */
@Mapper
public interface OrderProcessMapper extends BaseMapper<OrderProcess> {

    @Select("SELECT * FROM order_process WHERE order_id = #{orderId} ORDER BY create_time ASC, id ASC")
    List<OrderProcess> selectByOrder(@Param("orderId") Long orderId);

    /**
     * 上一条流转时间，用于计算本环节耗时
     */
    @Select("SELECT create_time FROM order_process WHERE order_id = #{orderId} ORDER BY id DESC LIMIT 1")
    LocalDateTime selectLastTime(@Param("orderId") Long orderId);
}
