package com.park.om.service;

import com.park.om.mapper.MaintenanceStaffMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 运维人员服务
 */
@Service
@RequiredArgsConstructor
public class EngineerService {

    private final MaintenanceStaffMapper staffMapper;

    /**
     * 运维人员档案列表（含实时在办工单数）
     */
    public List<Map<String, Object>> staffList() {
        return staffMapper.selectStaffList();
    }
}
