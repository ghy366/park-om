package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.OrderEvaluation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 工单评价 Mapper
 */
@Mapper
public interface OrderEvaluationMapper extends BaseMapper<OrderEvaluation> {

    @Select("SELECT * FROM order_evaluation WHERE order_id = #{orderId} LIMIT 1")
    OrderEvaluation selectByOrder(@Param("orderId") Long orderId);

    /**
     * 平均综合评分，无评价时返回 0
     */
    @Select("SELECT IFNULL(AVG(score), 0) FROM order_evaluation")
    double selectAvgScore();
}
