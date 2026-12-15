package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.AlarmRuleDTO;
import com.park.om.security.SecurityUtils;
import com.park.om.service.AlarmRuleService;
import com.park.om.vo.AlarmRuleVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/alarms/rules")
@RequiredArgsConstructor
public class AlarmRuleController {

    private final AlarmRuleService ruleService;

    @GetMapping
    @PreAuthorize("hasAuthority('alarm:rule:list')")
    public Result<List<AlarmRuleVO>> list() {
        return Result.success(ruleService.list());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('alarm:rule:edit')")
    @OpLog(module = "告警规则", operation = "新增规则")
    public Result<Long> create(@Valid @RequestBody AlarmRuleDTO dto) {
        return Result.success(ruleService.create(dto, SecurityUtils.getLoginUser()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('alarm:rule:edit')")
    @OpLog(module = "告警规则", operation = "修改规则")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AlarmRuleDTO dto) {
        ruleService.update(id, dto, SecurityUtils.getLoginUser());
        return Result.success();
    }

    @PutMapping("/{id}/enable")
    @PreAuthorize("hasAuthority('alarm:rule:edit')")
    @OpLog(module = "告警规则", operation = "启用停用规则")
    public Result<Void> enable(@PathVariable Long id, @RequestParam Integer enabled) {
        ruleService.enable(id, enabled, SecurityUtils.getLoginUser());
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('alarm:rule:edit')")
    @OpLog(module = "告警规则", operation = "删除规则")
    public Result<Void> delete(@PathVariable Long id) {
        ruleService.delete(id, SecurityUtils.getLoginUser());
        return Result.success();
    }
}
