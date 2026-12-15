package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 数据分析接口
 */
@Tag(name = "数据分析")
@RestController
@RequestMapping("/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(summary = "总览指标")
    @GetMapping("/summary")
    @PreAuthorize("hasAnyAuthority('statistics:view','dashboard:view')")
    public Result<Map<String, Object>> summary() {
        return Result.success(statisticsService.summary());
    }

    @Operation(summary = "工单趋势")
    @GetMapping("/order-trend")
    @PreAuthorize("hasAuthority('statistics:view')")
    public Result<List<Map<String, Object>>> orderTrend(@RequestParam(defaultValue = "14") int days) {
        return Result.success(statisticsService.orderTrend(Math.min(Math.max(days, 7), 60)));
    }

    @Operation(summary = "告警趋势")
    @GetMapping("/alarm-trend")
    @PreAuthorize("hasAuthority('statistics:view')")
    public Result<List<Map<String, Object>>> alarmTrend(@RequestParam(defaultValue = "14") int days) {
        return Result.success(statisticsService.alarmTrend(Math.min(Math.max(days, 7), 60)));
    }

    @Operation(summary = "故障类型分布")
    @GetMapping("/fault-distribution")
    @PreAuthorize("hasAuthority('statistics:view')")
    public Result<List<Map<String, Object>>> faultDistribution() {
        return Result.success(statisticsService.faultDistribution());
    }

    @Operation(summary = "工程师绩效排行")
    @GetMapping("/engineer-rank")
    @PreAuthorize("hasAuthority('statistics:view')")
    public Result<List<Map<String, Object>>> engineerRank() {
        return Result.success(statisticsService.engineerRank());
    }
}
