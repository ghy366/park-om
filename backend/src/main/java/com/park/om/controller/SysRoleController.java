package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.dto.RolePermissionDTO;
import com.park.om.dto.RoleSaveDTO;
import com.park.om.entity.SysPermission;
import com.park.om.service.SysRoleService;
import com.park.om.vo.RoleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色接口：列表 + 增删改 + 权限分配
 */
@Tag(name = "角色管理")
@RestController
@RequestMapping("/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @Operation(summary = "角色下拉选项")
    @GetMapping("/options")
    @PreAuthorize("hasAnyAuthority('system:user:list','system:role:list')")
    public Result<List<RoleVO>> options() {
        return Result.success(roleService.options());
    }

    @Operation(summary = "角色列表")
    @GetMapping
    @PreAuthorize("hasAuthority('system:role:list')")
    public Result<List<RoleVO>> list() {
        return Result.success(roleService.listAll());
    }

    @Operation(summary = "全量权限列表（组树用）")
    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('system:role:list')")
    public Result<List<SysPermission>> permissions() {
        return Result.success(roleService.allPermissions());
    }

    @Operation(summary = "角色已分配权限ID")
    @GetMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('system:role:list')")
    public Result<List<Long>> permissionIds(@PathVariable Long id) {
        return Result.success(roleService.permissionIds(id));
    }

    @Operation(summary = "新增角色")
    @PostMapping
    @PreAuthorize("hasAuthority('system:role:list')")
    @OpLog(module = "角色管理", operation = "新增角色")
    public Result<Long> create(@Valid @RequestBody RoleSaveDTO dto) {
        return Result.success("新增成功", roleService.create(dto));
    }

    @Operation(summary = "编辑角色")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:list')")
    @OpLog(module = "角色管理", operation = "编辑角色")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveDTO dto) {
        roleService.update(id, dto);
        return Result.success("保存成功", null);
    }

    @Operation(summary = "删除角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:list')")
    @OpLog(module = "角色管理", operation = "删除角色")
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.success("删除成功", null);
    }

    @Operation(summary = "保存角色权限")
    @PutMapping("/permissions")
    @PreAuthorize("hasAuthority('system:role:list')")
    @OpLog(module = "角色管理", operation = "保存角色权限")
    public Result<Void> assignPermissions(@Valid @RequestBody RolePermissionDTO dto) {
        roleService.assignPermissions(dto.getRoleId(), dto.getPermissionIds());
        return Result.success("权限已保存", null);
    }
}
