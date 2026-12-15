package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.service.MonitorEngine;
import com.park.om.vo.MonitorRunVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 模拟监控引擎运行状态（MOCK，非真实 SNMP） */
@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorEngine monitorEngine;

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('alarm:list')")
    public Result<Map<String, Object>> status() {
        return Result.success(monitorEngine.status());
    }

    /** 手动触发一次全量 MOCK 检测，仅管理员 */
    @PostMapping("/run")
    @PreAuthorize("hasAuthority('alarm:test')")
    @OpLog(module = "模拟监控", operation = "手动执行一次监控检测")
    public Result<MonitorRunVO> run() {
        return Result.success(monitorEngine.runOnce());
    }

    /** 仅管理员：运行时开关，关闭后定时任务不再生成 MOCK 告警 */
    @PutMapping("/switch")
    @PreAuthorize("hasAuthority('alarm:test')")
    @OpLog(module = "模拟监控", operation = "切换监控开关")
    public Result<Boolean> switchEngine(@RequestParam Boolean enabled) {
        return Result.success(monitorEngine.setEnabled(Boolean.TRUE.equals(enabled)));
    }
}
