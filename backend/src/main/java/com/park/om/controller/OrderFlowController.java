package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.OrderAuditDTO;
import com.park.om.dto.OrderCreateDTO;
import com.park.om.dto.OrderDispatchDTO;
import com.park.om.dto.OrderEvaluateDTO;
import com.park.om.dto.OrderProcessDTO;
import com.park.om.dto.OrderCancelDTO;
import com.park.om.dto.OrderReturnDTO;
import com.park.om.dto.OrderUpdateDTO;
import com.park.om.dto.OrderVerifyDTO;
import com.park.om.security.SecurityUtils;
import com.park.om.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工单流转接口
 * <p>
 * 每个动作都对应状态机中的一个 Transition，Controller 只做参数接收与权限声明，
 * 不做任何状态判断，避免状态规则散落在多处。
 */
@Tag(name = "工单流转", description = "报修、审核、派单、接单、维修、验收、评价")
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderFlowController {

    private final OrderService orderService;

    @Operation(summary = "提交报修")
    @PostMapping
    @PreAuthorize("hasAuthority('order:create')")
    @OpLog(module = "工单中心", operation = "提交报修")
    public Result<Long> create(@Valid @RequestBody OrderCreateDTO dto) {
        return Result.success("报修提交成功", orderService.create(dto, SecurityUtils.getLoginUser()));
    }

    @Operation(summary = "修改报修信息（仅待审核、仅本人）")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('order:create')")
    @OpLog(module = "工单中心", operation = "修改报修信息")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody OrderUpdateDTO dto) {
        orderService.update(id, dto, SecurityUtils.getLoginUser());
        return Result.success("修改成功", null);
    }

    @Operation(summary = "撤销工单（待审核 / 待派单）")
    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('order:cancel')")
    @OpLog(module = "工单中心", operation = "撤销工单")
    public Result<Void> cancel(@PathVariable Long id,
                               @RequestBody(required = false) OrderCancelDTO dto) {
        orderService.cancel(id, dto == null ? null : dto.getReason(), SecurityUtils.getLoginUser());
        return Result.success("工单已撤销", null);
    }

    @Operation(summary = "审核工单")
    @PutMapping("/{id}/audit")
    @PreAuthorize("hasAuthority('order:review')")
    @OpLog(module = "工单中心", operation = "审核工单")
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody OrderAuditDTO dto) {
        orderService.audit(id, dto, SecurityUtils.getLoginUser());
        return Result.success("审核完成", null);
    }

    @Operation(summary = "派单 / 重新派单")
    @PutMapping("/{id}/dispatch")
    @PreAuthorize("hasAuthority('order:dispatch')")
    @OpLog(module = "工单中心", operation = "派单")
    public Result<Void> dispatch(@PathVariable Long id, @Valid @RequestBody OrderDispatchDTO dto) {
        orderService.dispatch(id, dto, SecurityUtils.getLoginUser());
        return Result.success("派单成功", null);
    }

    @Operation(summary = "工程师接单")
    @PutMapping("/{id}/accept")
    @PreAuthorize("hasAuthority('order:accept')")
    @OpLog(module = "工单中心", operation = "工程师接单")
    public Result<Void> accept(@PathVariable Long id) {
        orderService.accept(id, SecurityUtils.getLoginUser());
        return Result.success("接单成功", null);
    }

    @Operation(summary = "工程师退回工单")
    @PutMapping("/{id}/return")
    @PreAuthorize("hasAuthority('order:accept')")
    @OpLog(module = "工单中心", operation = "工程师退回工单")
    public Result<Void> engineerReturn(@PathVariable Long id, @Valid @RequestBody OrderReturnDTO dto) {
        orderService.engineerReturn(id, dto, SecurityUtils.getLoginUser());
        return Result.success("工单已退回", null);
    }

    @Operation(summary = "提交维修结果")
    @PutMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('order:process')")
    @OpLog(module = "工单中心", operation = "提交维修结果")
    public Result<Void> submitResult(@PathVariable Long id, @Valid @RequestBody OrderProcessDTO dto) {
        orderService.submitResult(id, dto, SecurityUtils.getLoginUser());
        return Result.success("维修结果已提交，等待用户验收", null);
    }

    @Operation(summary = "用户验收")
    @PutMapping("/{id}/verify")
    @PreAuthorize("hasAuthority('order:verify')")
    @OpLog(module = "工单中心", operation = "用户验收")
    public Result<Void> verify(@PathVariable Long id, @Valid @RequestBody OrderVerifyDTO dto) {
        orderService.verify(id, dto, SecurityUtils.getLoginUser());
        return Result.success("验收完成", null);
    }

    @Operation(summary = "工单评价（每单一次）")
    @PutMapping("/{id}/evaluate")
    @PreAuthorize("hasAuthority('order:evaluate')")
    @OpLog(module = "工单中心", operation = "工单评价")
    public Result<Void> evaluate(@PathVariable Long id, @Valid @RequestBody OrderEvaluateDTO dto) {
        orderService.evaluate(id, dto, SecurityUtils.getLoginUser());
        return Result.success("评价提交成功", null);
    }
}
