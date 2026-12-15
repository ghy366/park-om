package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.OrderDispatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 派单记录 Mapper
 */
@Mapper
public interface OrderDispatchMapper extends BaseMapper<OrderDispatch> {

    @Select("SELECT * FROM order_dispatch WHERE order_id = #{orderId} ORDER BY id DESC")
    List<OrderDispatch> selectByOrder(@Param("orderId") Long orderId);

    /**
     * 当前生效的派单记录（待接单状态）
     */
    @Select("SELECT * FROM order_dispatch WHERE order_id = #{orderId} AND accept_status = 0 "
            + "ORDER BY id DESC LIMIT 1")
    OrderDispatch selectPendingByOrder(@Param("orderId") Long orderId);

    @Update("UPDATE order_dispatch SET accept_status = #{acceptStatus}, accept_time = NOW(), "
            + "reject_reason = #{reason} WHERE id = #{id}")
    int updateAccept(@Param("id") Long id,
                     @Param("acceptStatus") Integer acceptStatus,
                     @Param("reason") String reason);

    /**
     * 派单时作废该工单其余未接单的派单记录（转派场景）
     */
    @Update("UPDATE order_dispatch SET accept_status = 2, reject_reason = '管理员转派，本条派单失效' "
            + "WHERE order_id = #{orderId} AND accept_status = 0")
    int invalidatePending(@Param("orderId") Long orderId);
}
