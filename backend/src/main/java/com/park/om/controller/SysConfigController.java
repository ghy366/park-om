package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.ConfigUpdateDTO;
import com.park.om.entity.SysConfig;
import com.park.om.service.SysConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统配置接口
 */
@Tag(name = "系统配置")
@RestController
@RequestMapping("/system/configs")
@RequiredArgsConstructor
public class SysConfigController {

    private final SysConfigService configService;

    @Operation(summary = "配置项列表")
    @GetMapping
    @PreAuthorize("hasAuthority('system:config:list')")
    public Result<List<SysConfig>> list() {
        return Result.success(configService.listAll());
    }

    @Operation(summary = "修改配置值")
    @PutMapping
    @PreAuthorize("hasAuthority('system:config:list')")
    @OpLog(module = "系统配置", operation = "修改系统配置")
    public Result<Void> update(@Valid @RequestBody ConfigUpdateDTO dto) {
        configService.updateValue(dto.getId(), dto.getValue());
        return Result.success("保存成功", null);
    }
}
