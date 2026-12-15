package com.park.om.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.entity.SysPermission;
import com.park.om.entity.SysRole;
import com.park.om.entity.SysUser;
import com.park.om.mapper.SysPermissionMapper;
import com.park.om.mapper.SysRoleMapper;
import com.park.om.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户身份加载：登录认证与 JWT 过滤器共用
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (user == null) {
            // 统一提示，避免暴露账号是否存在
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        return buildLoginUser(user);
    }

    /**
     * 根据用户ID加载（JWT 过滤器使用），用户被删除或禁用时返回 null
     */
    public LoginUser loadByUserId(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return buildLoginUser(user);
    }

    private LoginUser buildLoginUser(SysUser user) {
        List<SysRole> roles = roleMapper.selectByUserId(user.getId());
        List<SysPermission> permissions = new ArrayList<>();
        if (!roles.isEmpty()) {
            permissions = permissionMapper.selectByUserId(user.getId());
        }
        return new LoginUser(user, roles, permissions);
    }
}
