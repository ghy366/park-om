package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.enums.OrderStatus;
import com.park.om.entity.DeviceAlarm;
import com.park.om.entity.MaintenanceOrder;
import com.park.om.entity.MaintenanceStaff;
import com.park.om.entity.NetworkDevice;
import com.park.om.mapper.DeviceAlarmMapper;
import com.park.om.mapper.MaintenanceStaffMapper;
import com.park.om.mapper.NetworkDeviceMapper;
import com.park.om.mapper.StatisticsMapper;
import com.park.om.mapper.MaintenanceOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据分析服务：汇总概览 + 各维度趋势/分布
 */
@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final StatisticsMapper statisticsMapper;
    private final MaintenanceOrderMapper orderMapper;
    private final DeviceAlarmMapper alarmMapper;
    private final NetworkDeviceMapper deviceMapper;
    private final MaintenanceStaffMapper staffMapper;

    /**
     * 总览指标
     */
    public Map<String, Object> summary() {
        Map<String, Object> result = new HashMap<>();
        result.put("orderTotal", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getDeleted, 0)));
        result.put("orderActive", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getDeleted, 0)
                .in(MaintenanceOrder::getStatus,
                        OrderStatus.PENDING_ACCEPT.getCode(),
                        OrderStatus.PROCESSING.getCode(),
                        OrderStatus.PENDING_VERIFY.getCode())));
        result.put("orderCompleted", orderMapper.selectCount(new LambdaQueryWrapper<MaintenanceOrder>()
                .eq(MaintenanceOrder::getDeleted, 0)
                .eq(MaintenanceOrder::getStatus, OrderStatus.COMPLETED.getCode())));
        result.put("alarmTotal", alarmMapper.selectCount(new LambdaQueryWrapper<DeviceAlarm>()));
        result.put("alarmUnconfirmed", alarmMapper.selectCount(new LambdaQueryWrapper<DeviceAlarm>()
                .eq(DeviceAlarm::getStatus, 0)));
        result.put("deviceTotal", deviceMapper.selectCount(new LambdaQueryWrapper<NetworkDevice>()
                .eq(NetworkDevice::getDeleted, 0)));
        result.put("deviceFault", deviceMapper.selectCount(new LambdaQueryWrapper<NetworkDevice>()
                .eq(NetworkDevice::getDeleted, 0)
                .eq(NetworkDevice::getStatus, 2)));
        result.put("engineerCount", staffMapper.selectCount(new LambdaQueryWrapper<MaintenanceStaff>()
                .eq(MaintenanceStaff::getDeleted, 0)));
        return result;
    }

    /**
     * 工单趋势（近 N 天新增/完成）
     */
    public List<Map<String, Object>> orderTrend(int days) {
        return statisticsMapper.orderTrend(days);
    }

    /**
     * 告警趋势（近 N 天新增）
     */
    public List<Map<String, Object>> alarmTrend(int days) {
        return statisticsMapper.alarmTrend(days);
    }

    /**
     * 故障类型分布
     */
    public List<Map<String, Object>> faultDistribution() {
        return statisticsMapper.faultDistribution();
    }

    /**
     * 工程师绩效排行
     */
    public List<Map<String, Object>> engineerRank() {
        return statisticsMapper.engineerRank();
    }
}
