package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.service.OrderSlaConfigService;
import com.park.om.service.OrderSlaService;
import com.park.om.vo.OrderSlaConfigVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 工单 SLA 配置与扫描接口
 * <p>
 * 查看权限：管理员 / 园区管理员（order:dispatch）与工单总览可见角色（order:stats）；
 * 修改与手动扫描仅管理员 / 园区管理员。
 */
@Tag(name = "工单 SLA", description = "时限规则、分级预警与逾期自动改派")
@RestController
@RequestMapping("/orders/sla")
@RequiredArgsConstructor
public class OrderSlaController {

    private final OrderSlaConfigService configService;
    private final OrderSlaService slaService;

    @Operation(summary = "SLA 配置")
    @GetMapping("/config")
    @PreAuthorize("hasAnyAuthority('order:dispatch','order:stats')")
    public Result<OrderSlaConfigVO> config() {
        return Result.success(configService.getConfig());
    }

    @Operation(summary = "保存 SLA 配置")
    @PutMapping("/config")
    @PreAuthorize("hasAuthority('order:dispatch')")
    @OpLog(module = "工单SLA", operation = "修改SLA与自动改派配置")
    public Result<OrderSlaConfigVO> save(@RequestBody OrderSlaConfigVO dto) {
        return Result.success("SLA 配置已保存", configService.saveConfig(dto));
    }

    @Operation(summary = "立即执行一次 SLA 扫描（预警升级 + 自动改派）")
    @PostMapping("/scan")
    @PreAuthorize("hasAuthority('order:dispatch')")
    public Result<Map<String, Object>> scan() {
        return Result.success("SLA 扫描完成", slaService.scan());
    }
}
