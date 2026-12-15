package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.RoleSaveDTO;
import com.park.om.entity.SysPermission;
import com.park.om.entity.SysRole;
import com.park.om.entity.SysRolePermission;
import com.park.om.entity.SysUserRole;
import com.park.om.mapper.SysPermissionMapper;
import com.park.om.mapper.SysRoleMapper;
import com.park.om.mapper.SysRolePermissionMapper;
import com.park.om.mapper.SysUserRoleMapper;
import com.park.om.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色服务：列表 + 角色增删改 + 权限分配
 * 种子数据中 id 1-4 为内置角色（ADMIN/MANAGER/ENGINEER/USER），编码不可改、不可删除。
 */
@Service
@RequiredArgsConstructor
public class SysRoleService {

    /** 内置角色 id 上限（1-4），由 02-init-data.sql 固定写入 */
    public static final long BUILT_IN_MAX_ID = 4;

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysPermissionMapper permissionMapper;

    /**
     * 角色下拉选项（只返回启用的角色）
     */
    public List<RoleVO> options() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getStatus, 1)
                .orderByAsc(SysRole::getSort));
        return roles.stream().map(this::toVO).toList();
    }

    public List<RoleVO> listAll() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .orderByAsc(SysRole::getSort));
        return roles.stream().map(this::toVO).toList();
    }

    /**
     * 新增角色
     */
    @Transactional
    public Long create(RoleSaveDTO dto) {
        Long count = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, dto.getRoleCode()));
        if (count != null && count > 0) {
            throw new BusinessException("角色编码已存在：" + dto.getRoleCode());
        }
        SysRole role = new SysRole();
        role.setRoleCode(dto.getRoleCode());
        role.setRoleName(dto.getRoleName());
        role.setDescription(dto.getDescription());
        role.setSort(dto.getSort() == null ? 99 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        roleMapper.insert(role);
        return role.getId();
    }

    /**
     * 编辑角色（内置角色仅允许调整描述/排序/状态，编码与名称锁定）
     */
    @Transactional
    public void update(Long id, RoleSaveDTO dto) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException("角色不存在或已删除");
        }
        boolean builtIn = id <= BUILT_IN_MAX_ID;
        if (!builtIn) {
            Long count = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, dto.getRoleCode())
                    .ne(SysRole::getId, id));
            if (count != null && count > 0) {
                throw new BusinessException("角色编码已存在：" + dto.getRoleCode());
            }
            role.setRoleCode(dto.getRoleCode());
            role.setRoleName(dto.getRoleName());
        }
        role.setDescription(dto.getDescription());
        role.setSort(dto.getSort() == null ? role.getSort() : dto.getSort());
        role.setStatus(dto.getStatus() == null ? role.getStatus() : dto.getStatus());
        roleMapper.updateById(role);
    }

    /**
     * 删除角色（内置角色不可删；有关联用户时禁止删除）
     */
    @Transactional
    public void delete(Long id) {
        if (id <= BUILT_IN_MAX_ID) {
            throw new BusinessException("内置角色不允许删除");
        }
        Long users = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, id));
        if (users != null && users > 0) {
            throw new BusinessException("该角色已分配给 " + users + " 个用户，请先解除关联");
        }
        roleMapper.deleteById(id);
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, id));
    }

    /**
     * 角色已分配的权限 ID
     */
    public List<Long> permissionIds(Long roleId) {
        return rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                        .eq(SysRolePermission::getRoleId, roleId))
                .stream().map(SysRolePermission::getPermissionId).toList();
    }

    /**
     * 全量权限列表（前端组树后供角色授权勾选）
     */
    public List<SysPermission> allPermissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                .eq(SysPermission::getStatus, 1)
                .orderByAsc(SysPermission::getParentId)
                .orderByAsc(SysPermission::getSort)
                .orderByAsc(SysPermission::getId));
    }

    /**
     * 覆盖式保存角色权限（内置角色禁止修改，避免误操作锁定系统）
     */
    @Transactional
    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        if (roleId <= BUILT_IN_MAX_ID) {
            throw new BusinessException("内置角色的权限不允许修改");
        }
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在或已删除");
        }
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, roleId));
        if (permissionIds != null && !permissionIds.isEmpty()) {
            for (Long pid : permissionIds) {
                SysRolePermission rp = new SysRolePermission();
                rp.setRoleId(roleId);
                rp.setPermissionId(pid);
                rolePermissionMapper.insert(rp);
            }
        }
    }

    private RoleVO toVO(SysRole role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDescription(role.getDescription());
        vo.setSort(role.getSort());
        vo.setStatus(role.getStatus());
        return vo;
    }
}
