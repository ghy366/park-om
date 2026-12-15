package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.dto.OrderQueryDTO;
import com.park.om.security.SecurityUtils;
import com.park.om.service.OrderService;
import com.park.om.vo.EngineerOptionVO;
import com.park.om.vo.FaultTypeVO;
import com.park.om.vo.OrderDetailVO;
import com.park.om.vo.OrderDeviceOptionVO;
import com.park.om.vo.OrderProcessVO;
import com.park.om.vo.OrderStatsVO;
import com.park.om.vo.OrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 工单查询接口
 * <p>
 * 接口权限由 {@code @PreAuthorize} 控制，数据范围由 {@code OrderScopeService} 控制：
 * 管理员/园区管理员看全部，工程师只看派给自己的，普通用户只看自己报修的。
 */
@Tag(name = "工单查询", description = "工单列表、详情、统计与流转历史")
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "工单分页（按当前用户数据范围过滤）")
    @GetMapping("/page")
    @PreAuthorize("hasAnyAuthority('order:list','order:mine')")
    public Result<PageResult<OrderVO>> page(OrderQueryDTO query) {
        return Result.success(orderService.page(query, SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "我的工单")
    @GetMapping("/my")
    @PreAuthorize("hasAuthority('order:mine')")
    public Result<PageResult<OrderVO>> my(OrderQueryDTO query) {
        return Result.success(orderService.myPage(query, SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "工单详情")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('order:detail')")
    public Result<OrderDetailVO> detail(@PathVariable Long id) {
        return Result.success(orderService.detail(id, SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "工单流转历史")
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAuthority('order:detail')")
    public Result<List<OrderProcessVO>> history(@PathVariable Long id) {
        return Result.success(orderService.history(id, SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "工单统计（总览）")
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('order:stats')")
    public Result<OrderStatsVO> stats() {
        return Result.success(orderService.stats(SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "工程师工作台：待接单 / 处理中 / 待验收")
    @GetMapping("/workbench")
    @PreAuthorize("hasAuthority('order:accept')")
    public Result<Map<String, Object>> workbench() {
        return Result.success(orderService.workbench(SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "可选工程师（含实时待处理工单数）")
    @GetMapping("/engineer-options")
    @PreAuthorize("hasAuthority('order:dispatch')")
    public Result<List<EngineerOptionVO>> engineerOptions() {
        return Result.success(orderService.engineerOptions());
    }

    @Operation(summary = "故障类型下拉")
    @GetMapping("/fault-types")
    @PreAuthorize("hasAnyAuthority('order:create','order:list','order:mine','order:detail')")
    public Result<List<FaultTypeVO>> faultTypes() {
        return Result.success(orderService.faultTypes());
    }

    @Operation(summary = "报修可选设备（支持关键字搜索）")
    @GetMapping("/device-options")
    @PreAuthorize("hasAuthority('order:create')")
    public Result<List<OrderDeviceOptionVO>> deviceOptions(@RequestParam(required = false) String keyword) {
        return Result.success(orderService.deviceOptions(keyword));
    }
}
