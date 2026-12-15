package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.AlarmCloseDTO;
import com.park.om.dto.AlarmConfirmDTO;
import com.park.om.dto.AlarmManualDTO;
import com.park.om.dto.AlarmOrderDTO;
import com.park.om.dto.AlarmQueryDTO;
import com.park.om.dto.TestTriggerDTO;
import com.park.om.security.SecurityUtils;
import com.park.om.service.AlarmOrderLinkService;
import com.park.om.service.AlarmService;
import com.park.om.service.MonitorEngine;
import com.park.om.vo.AlarmDetailVO;
import com.park.om.vo.AlarmHistoryVO;
import com.park.om.vo.AlarmStatsVO;
import com.park.om.vo.AlarmVO;
import com.park.om.vo.MonitorRunVO;
import com.park.om.vo.OrderDeviceOptionVO;
import com.park.om.mapper.NetworkDeviceMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 告警管理接口：每个方法都有 @PreAuthorize，数据范围再由 AlarmScopeService 收窄 */
@RestController
@RequestMapping("/alarms")
@RequiredArgsConstructor
public class AlarmController {

    private final AlarmService alarmService;
    private final AlarmOrderLinkService linkService;
    private final MonitorEngine monitorEngine;
    private final NetworkDeviceMapper deviceMapper;

    /** 人工上报告警的设备下拉，权限与告警上报一致（不复用 order:create） */
    @GetMapping("/device-options")
    @PreAuthorize("hasAuthority('alarm:manual')")
    public Result<List<OrderDeviceOptionVO>> deviceOptions(@RequestParam(required = false) String keyword) {
        return Result.success(deviceMapper.selectOrderDeviceOptions(keyword));
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('alarm:list')")
    public Result<PageResult<AlarmVO>> page(AlarmQueryDTO query) {
        return Result.success(alarmService.page(query, SecurityUtils.getLoginUser()));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('alarm:stats')")
    public Result<AlarmStatsVO> stats() {
        return Result.success(alarmService.stats(SecurityUtils.getLoginUser()));
    }

    @GetMapping("/unconfirmed")
    @PreAuthorize("hasAuthority('alarm:list')")
    public Result<List<AlarmVO>> unconfirmed() {
        return Result.success(alarmService.unconfirmed(SecurityUtils.getLoginUser()));
    }

    @GetMapping("/device/{deviceId}")
    @PreAuthorize("hasAuthority('alarm:list')")
    public Result<List<AlarmVO>> deviceAlarms(@PathVariable Long deviceId) {
        return Result.success(alarmService.deviceAlarms(deviceId, SecurityUtils.getLoginUser()));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAuthority('alarm:detail')")
    public Result<List<AlarmHistoryVO>> history(@PathVariable Long id) {
        return Result.success(alarmService.history(id, SecurityUtils.getLoginUser()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('alarm:detail')")
    public Result<AlarmDetailVO> detail(@PathVariable Long id) {
        return Result.success(alarmService.detail(id, SecurityUtils.getLoginUser()));
    }

    @PutMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('alarm:confirm')")
    @OpLog(module = "告警管理", operation = "确认告警")
    public Result<Void> confirm(@PathVariable Long id, @RequestBody(required = false) AlarmConfirmDTO dto) {
        alarmService.confirm(id, dto, SecurityUtils.getLoginUser());
        return Result.success();
    }

    @PutMapping("/{id}/close")
    @PreAuthorize("hasAuthority('alarm:close')")
    @OpLog(module = "告警管理", operation = "关闭告警")
    public Result<Void> close(@PathVariable Long id, @Valid @RequestBody AlarmCloseDTO dto) {
        alarmService.close(id, dto, SecurityUtils.getLoginUser());
        return Result.success();
    }

    @PostMapping("/manual")
    @PreAuthorize("hasAuthority('alarm:manual')")
    @OpLog(module = "告警管理", operation = "人工上报告警")
    public Result<Long> manual(@Valid @RequestBody AlarmManualDTO dto) {
        return Result.success(alarmService.manual(dto, SecurityUtils.getLoginUser()).getId());
    }

    @PostMapping("/{id}/order")
    @PreAuthorize("hasAuthority('alarm:order')")
    @OpLog(module = "告警管理", operation = "告警转维修工单")
    public Result<Long> createOrder(@PathVariable Long id,
                                    @RequestBody(required = false) AlarmOrderDTO dto) {
        return Result.success(linkService.createOrder(id, dto == null ? new AlarmOrderDTO() : dto,
                SecurityUtils.getLoginUser()));
    }

    /** 仅管理员：确定性 MOCK 指标触发一次规则检测，用于联调与测试 */
    @PostMapping("/test-trigger")
    @PreAuthorize("hasAuthority('alarm:test')")
    @OpLog(module = "告警管理", operation = "模拟监控测试触发")
    public Result<MonitorRunVO> testTrigger(@Valid @RequestBody TestTriggerDTO dto) {
        return Result.success(monitorEngine.runDeterministic(dto));
    }
}
