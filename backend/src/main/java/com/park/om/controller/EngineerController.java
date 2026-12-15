package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.service.EngineerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 运维人员接口
 */
@Tag(name = "运维人员")
@RestController
@RequestMapping("/engineers")
@RequiredArgsConstructor
public class EngineerController {

    private final EngineerService engineerService;

    @Operation(summary = "运维人员档案列表")
    @GetMapping
    @PreAuthorize("hasAuthority('park:engineer:list')")
    public Result<List<Map<String, Object>>> list() {
        return Result.success(engineerService.staffList());
    }
}
