package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.ChangePasswordDTO;
import com.park.om.dto.LoginDTO;
import com.park.om.service.AuthService;
import com.park.om.vo.AuthInfoVO;
import com.park.om.vo.LoginVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证接口
 */
@Tag(name = "认证管理", description = "登录、登出、当前用户信息、修改密码")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto, HttpServletRequest request) {
        return Result.success("登录成功", authService.login(dto, request));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    @OpLog(module = "认证", operation = "退出登录")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return Result.success("已退出登录", null);
    }

    @Operation(summary = "当前登录用户信息与动态菜单")
    @GetMapping("/info")
    public Result<AuthInfoVO> info() {
        return Result.success(authService.info());
    }

    @Operation(summary = "当前用户权限标识")
    @GetMapping("/permissions")
    public Result<Map<String, Object>> permissions() {
        return Result.success(authService.permissions());
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    @OpLog(module = "认证", operation = "修改密码")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        authService.changePassword(dto.getOldPassword(), dto.getNewPassword());
        return Result.success("密码修改成功，请使用新密码重新登录", null);
    }
}
