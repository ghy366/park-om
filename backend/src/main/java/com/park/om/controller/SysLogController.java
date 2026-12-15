package com.park.om.controller;

import com.park.om.common.PageResult;
import com.park.om.common.Result;
import com.park.om.dto.LogQueryDTO;
import com.park.om.entity.LoginLog;
import com.park.om.entity.OperationLog;
import com.park.om.service.SysLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 日志审计接口：操作日志 + 登录日志
 */
@Tag(name = "日志审计")
@RestController
@RequestMapping("/system/logs")
@RequiredArgsConstructor
public class SysLogController {

    private final SysLogService logService;

    @Operation(summary = "操作日志分页")
    @GetMapping
    @PreAuthorize("hasAuthority('system:log:list')")
    public Result<PageResult<OperationLog>> operationPage(@Valid LogQueryDTO query) {
        return Result.success(logService.operationPage(query));
    }

    @Operation(summary = "登录日志分页")
    @GetMapping("/login")
    @PreAuthorize("hasAuthority('system:log:list')")
    public Result<PageResult<LoginLog>> loginPage(@Valid LogQueryDTO query) {
        return Result.success(logService.loginPage(query));
    }
}
