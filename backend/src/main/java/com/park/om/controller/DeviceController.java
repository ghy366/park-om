package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.DeviceDTO;
import com.park.om.dto.DeviceQueryDTO;
import com.park.om.dto.DeviceStatusDTO;
import com.park.om.service.DeviceService;
import com.park.om.vo.DeviceAlarmVO;
import com.park.om.vo.DeviceDetailVO;
import com.park.om.vo.DeviceOrderVO;
import com.park.om.vo.DeviceStatsVO;
import com.park.om.vo.DeviceStatusLogVO;
import com.park.om.vo.DeviceVO;
import com.park.om.vo.OptionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 网络设备管理
 */
@Tag(name = "网络设备管理", description = "设备档案、状态管理、详情聚合")
@RestController
@RequestMapping("/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;

    @Operation(summary = "设备分页查询")
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('park:device:list')")
    public Result<PageResult<DeviceVO>> page(@Valid DeviceQueryDTO query) {
        return Result.success(deviceService.page(query));
    }

    @Operation(summary = "设备状态统计")
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('park:device:list')")
    public Result<DeviceStatsVO> stats() {
        return Result.success(deviceService.stats());
    }

    @Operation(summary = "设备类型选项")
    @GetMapping("/type-options")
    @PreAuthorize("hasAuthority('park:device:list')")
    public Result<List<OptionVO>> typeOptions() {
        return Result.success(deviceService.typeOptions());
    }

    @Operation(summary = "设备详情（基本信息 + 工单 + 告警 + 维修历史 + 状态历史）")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('park:device:detail')")
    public Result<DeviceDetailVO> detail(@PathVariable Long id) {
        return Result.success(deviceService.detail(id));
    }

    @Operation(summary = "设备关联工单")
    @GetMapping("/{id}/orders")
    @PreAuthorize("hasAuthority('park:device:detail')")
    public Result<List<DeviceOrderVO>> orders(@PathVariable Long id) {
        return Result.success(deviceService.listOrders(id));
    }

    @Operation(summary = "设备告警记录")
    @GetMapping("/{id}/alarms")
    @PreAuthorize("hasAuthority('park:device:detail')")
    public Result<List<DeviceAlarmVO>> alarms(@PathVariable Long id) {
        return Result.success(deviceService.listAlarms(id));
    }

    @Operation(summary = "设备状态变更历史")
    @GetMapping("/{id}/status-logs")
    @PreAuthorize("hasAuthority('park:device:detail')")
    public Result<List<DeviceStatusLogVO>> statusLogs(@PathVariable Long id) {
        return Result.success(deviceService.listStatusLogs(id));
    }

    @Operation(summary = "新增设备")
    @PostMapping
    @PreAuthorize("hasAuthority('park:device:add')")
    @OpLog(module = "设备管理", operation = "新增设备")
    public Result<Long> create(@Valid @RequestBody DeviceDTO dto) {
        return Result.success("新增成功", deviceService.create(dto));
    }

    @Operation(summary = "编辑设备")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('park:device:edit')")
    @OpLog(module = "设备管理", operation = "编辑设备")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody DeviceDTO dto) {
        deviceService.update(id, dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "变更设备状态")
    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('park:device:status')")
    @OpLog(module = "设备管理", operation = "变更设备状态")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody DeviceStatusDTO dto) {
        deviceService.updateStatus(id, dto);
        return Result.success("状态已更新", null);
    }

    @Operation(summary = "删除设备（逻辑删除）")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('park:device:delete')")
    @OpLog(module = "设备管理", operation = "删除设备")
    public Result<Void> delete(@PathVariable Long id) {
        deviceService.delete(id);
        return Result.success("删除成功", null);
    }
}
