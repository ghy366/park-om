package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.park.om.common.PageResult;
import com.park.om.common.ResultCode;
import com.park.om.common.exception.BusinessException;
import com.park.om.dto.UserCreateDTO;
import com.park.om.dto.UserQueryDTO;
import com.park.om.dto.UserUpdateDTO;
import com.park.om.entity.SysRole;
import com.park.om.entity.SysUser;
import com.park.om.entity.SysUserRole;
import com.park.om.mapper.SysRoleMapper;
import com.park.om.mapper.SysUserMapper;
import com.park.om.mapper.SysUserRoleMapper;
import com.park.om.security.SecurityUtils;
import com.park.om.security.TokenBlacklistService;
import com.park.om.vo.RoleVO;
import com.park.om.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserService {

    /** 重置密码使用的默认密码 */
    public static final String DEFAULT_PASSWORD = "123456";

    /** 内置超级管理员ID，不允许禁用或删除 */
    private static final Long BUILTIN_ADMIN_ID = 1L;

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenBlacklistService tokenBlacklistService;

    /**
     * 分页查询
     */
    public PageResult<UserVO> page(UserQueryDTO dto) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(dto.getKeyword())) {
            String keyword = dto.getKeyword().trim();
            wrapper.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getRealName, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        wrapper.eq(dto.getStatus() != null, SysUser::getStatus, dto.getStatus());
        wrapper.like(StringUtils.hasText(dto.getDeptName()), SysUser::getDeptName, dto.getDeptName());
        if (dto.getRoleId() != null) {
            wrapper.inSql(SysUser::getId, "SELECT user_id FROM sys_user_role WHERE role_id = " + dto.getRoleId());
        }
        wrapper.orderByAsc(SysUser::getId);

        Page<SysUser> page = userMapper.selectPage(new Page<>(dto.getPage(), dto.getSize()), wrapper);
        return PageResult.of(page, toVOList(page.getRecords()));
    }

    public UserVO detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        return toVOList(List.of(user)).get(0);
    }

    /**
     * 新增用户
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(UserCreateDTO dto) {
        String username = dto.getUsername().trim();
        if (userMapper.countByUsernameIgnoreLogicDelete(username) > 0) {
            throw new BusinessException(ResultCode.DATA_EXISTS.getCode(), "登录账号已存在，请更换账号");
        }
        List<SysRole> roles = checkRoles(dto.getRoleIds());

        SysUser user = new SysUser();
        user.setUsername(username);
        String rawPassword = StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD;
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRealName(dto.getRealName().trim());
        user.setPhone(emptyToNull(dto.getPhone()));
        user.setEmail(emptyToNull(dto.getEmail()));
        user.setDeptName(emptyToNull(dto.getDeptName()));
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        user.setRemark(dto.getRemark());
        userMapper.insert(user);

        saveUserRoles(user.getId(), roles.stream().map(SysRole::getId).toList());
        return user.getId();
    }

    /**
     * 编辑用户（账号不可修改）
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, UserUpdateDTO dto) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setRealName(dto.getRealName().trim());
        update.setPhone(emptyToNull(dto.getPhone()));
        update.setEmail(emptyToNull(dto.getEmail()));
        update.setDeptName(emptyToNull(dto.getDeptName()));
        update.setRemark(dto.getRemark());
        if (dto.getStatus() != null) {
            checkCanDisable(id, dto.getStatus());
            update.setStatus(dto.getStatus());
        }
        userMapper.updateById(update);

        if (dto.getRoleIds() != null && !dto.getRoleIds().isEmpty()) {
            List<SysRole> roles = checkRoles(dto.getRoleIds());
            if (BUILTIN_ADMIN_ID.equals(id) && roles.stream().noneMatch(r -> "ADMIN".equals(r.getRoleCode()))) {
                throw new BusinessException("内置管理员必须保留系统管理员角色");
            }
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
            saveUserRoles(id, roles.stream().map(SysRole::getId).toList());
            // 角色变更后强制重新登录，避免旧权限继续生效
            tokenBlacklistService.invalidateUser(id);
        }
        if (dto.getStatus() != null && dto.getStatus() == 0) {
            tokenBlacklistService.invalidateUser(id);
        }
    }

    /**
     * 启用 / 禁用
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        checkCanDisable(id, status);
        SysUser update = new SysUser();
        update.setId(id);
        update.setStatus(status);
        userMapper.updateById(update);
        if (status == 0) {
            tokenBlacklistService.invalidateUser(id);
        }
    }

    /**
     * 分配角色
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, List<Long> roleIds) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        List<SysRole> roles = checkRoles(roleIds);
        if (BUILTIN_ADMIN_ID.equals(id) && roles.stream().noneMatch(r -> "ADMIN".equals(r.getRoleCode()))) {
            throw new BusinessException("内置管理员必须保留系统管理员角色");
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        saveUserRoles(id, roles.stream().map(SysRole::getId).toList());
        tokenBlacklistService.invalidateUser(id);
    }

    /**
     * 重置密码
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String newPassword) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        String raw = StringUtils.hasText(newPassword) ? newPassword : DEFAULT_PASSWORD;
        SysUser update = new SysUser();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(raw));
        userMapper.updateById(update);
        tokenBlacklistService.invalidateUser(id);
    }

    /**
     * 逻辑删除
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (BUILTIN_ADMIN_ID.equals(id)) {
            throw new BusinessException("内置管理员账号不允许删除");
        }
        if (id.equals(SecurityUtils.getUserId())) {
            throw new BusinessException("不能删除当前登录账号");
        }
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        userMapper.deleteById(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        tokenBlacklistService.invalidateUser(id);
    }

    /* -------------------------------------------------- */

    private void checkCanDisable(Long id, Integer status) {
        if (status != null && status == 0) {
            if (BUILTIN_ADMIN_ID.equals(id)) {
                throw new BusinessException("内置管理员账号不允许禁用");
            }
            if (id.equals(SecurityUtils.getUserId())) {
                throw new BusinessException("不能禁用当前登录账号");
            }
        }
    }

    private List<SysRole> checkRoles(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException("请至少选择一个角色");
        }
        Set<Long> distinct = new HashSet<>(roleIds);
        List<SysRole> roles = roleMapper.selectBatchIds(distinct);
        if (roles.size() != distinct.size()) {
            throw new BusinessException("选择的角色不存在或已被删除");
        }
        if (roles.stream().anyMatch(r -> r.getStatus() != null && r.getStatus() == 0)) {
            throw new BusinessException("选择的角色已被禁用");
        }
        return roles;
    }

    private void saveUserRoles(Long userId, List<Long> roleIds) {
        for (Long roleId : roleIds) {
            SysUserRole link = new SysUserRole();
            link.setUserId(userId);
            link.setRoleId(roleId);
            userRoleMapper.insert(link);
        }
    }

    /**
     * 批量组装用户视图，避免 N+1 查询
     */
    private List<UserVO> toVOList(List<SysUser> users) {
        if (users.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = users.stream().map(SysUser::getId).toList();
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, userIds));
        Set<Long> roleIds = links.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        Map<Long, SysRole> roleMap = roleIds.isEmpty() ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream().collect(Collectors.toMap(SysRole::getId, r -> r));

        Map<Long, List<RoleVO>> userRoleMap = new HashMap<>();
        for (SysUserRole link : links) {
            SysRole role = roleMap.get(link.getRoleId());
            if (role != null) {
                userRoleMap.computeIfAbsent(link.getUserId(), k -> new ArrayList<>()).add(toRoleVO(role));
            }
        }

        List<UserVO> result = new ArrayList<>(users.size());
        for (SysUser user : users) {
            UserVO vo = new UserVO();
            vo.setId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setRealName(user.getRealName());
            vo.setPhone(user.getPhone());
            vo.setEmail(user.getEmail());
            vo.setAvatar(user.getAvatar());
            vo.setDeptName(user.getDeptName());
            vo.setStatus(user.getStatus());
            vo.setRemark(user.getRemark());
            vo.setLastLoginTime(user.getLastLoginTime());
            vo.setLastLoginIp(user.getLastLoginIp());
            vo.setCreateTime(user.getCreateTime());
            vo.setRoles(userRoleMap.getOrDefault(user.getId(), List.of()));
            result.add(vo);
        }
        return result;
    }

    private RoleVO toRoleVO(SysRole role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDescription(role.getDescription());
        vo.setStatus(role.getStatus());
        return vo;
    }

    private String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
