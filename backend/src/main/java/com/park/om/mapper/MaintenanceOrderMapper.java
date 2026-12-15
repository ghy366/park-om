package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.vo.EngineerOptionVO;
import com.park.om.vo.OrderStatusCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 工单 Mapper
 */
@Mapper
public interface MaintenanceOrderMapper extends BaseMapper<MaintenanceOrder> {

    /**
     * 状态计数（一次查询拿到全部状态分布）
     */
    @Select("SELECT status AS status, COUNT(*) AS total FROM maintenance_order "
            + "WHERE deleted = 0 GROUP BY status")
    List<OrderStatusCountVO> selectStatusCount();

    /**
     * 各工程师当前待处理工单数（待接单 + 处理中）
     */
    @Select("SELECT engineer_id AS engineerId, COUNT(*) AS pendingCount FROM maintenance_order "
            + "WHERE deleted = 0 AND engineer_id IS NOT NULL AND status IN (30, 40) "
            + "GROUP BY engineer_id")
    List<EngineerOptionVO> selectEngineerWorkload();

    /**
     * 按条件统计数量，用于总览卡的「今日新增 / 已逾期」
     */
    @Select("SELECT COUNT(*) FROM maintenance_order WHERE deleted = 0 AND DATE(create_time) = CURDATE()")
    long countToday();

    @Select("SELECT COUNT(*) FROM maintenance_order WHERE deleted = 0 "
            + "AND status IN (30, 40, 50) AND expect_time IS NOT NULL AND expect_time < NOW()")
    long countOverdue();

    @Select("SELECT COUNT(*) FROM maintenance_order WHERE deleted = 0 AND status = #{status}")
    long countByStatus(@Param("status") Integer status);

    /**
     * 条件更新状态：并发场景下的乐观控制
     * <p>
     * 只有当数据库中的状态仍等于期望的 from 状态时才更新，
     * 返回 0 表示工单已被其他请求改变，调用方必须抛出业务异常。
     */
    @Update("UPDATE maintenance_order SET status = #{to}, update_time = NOW() "
            + "WHERE id = #{id} AND status = #{from} AND deleted = 0")
    int updateStatusCas(@Param("id") Long id, @Param("from") Integer from, @Param("to") Integer to);

    /**
     * 生成工单号时查询当日最大编号
     */
    @Select("SELECT MAX(order_no) FROM maintenance_order WHERE order_no LIKE CONCAT('WO', #{datePart}, '%')")
    String selectMaxOrderNo(@Param("datePart") String datePart);
}
