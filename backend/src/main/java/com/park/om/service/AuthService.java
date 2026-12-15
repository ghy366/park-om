package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.park.om.common.ResultCode;
import com.park.om.common.exception.BusinessException;
import com.park.om.common.util.WebUtils;
import com.park.om.dto.LoginDTO;
import com.park.om.entity.SysPermission;
import com.park.om.entity.SysUser;
import com.park.om.mapper.SysPermissionMapper;
import com.park.om.mapper.SysUserMapper;
import com.park.om.security.JwtUtils;
import com.park.om.security.LoginUser;
import com.park.om.security.SecurityUtils;
import com.park.om.security.TokenBlacklistService;
import com.park.om.security.UserDetailsServiceImpl;
import com.park.om.vo.AuthInfoVO;
import com.park.om.vo.LoginVO;
import com.park.om.vo.MenuVO;
import com.park.om.vo.RoleVO;
import com.park.om.vo.UserInfoVO;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证服务：登录、登出、当前用户信息、修改密码
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserDetailsServiceImpl userDetailsService;
    private final MenuService menuService;
    private final SysUserMapper userMapper;
    private final SysPermissionMapper permissionMapper;
    private final LoginLogService loginLogService;
    private final PasswordEncoder passwordEncoder;

    /**
     * 登录
     */
    @Transactional(rollbackFor = Exception.class)
    public LoginVO login(LoginDTO dto, HttpServletRequest request) {
        String username = dto.getUsername() == null ? "" : dto.getUsername().trim();
        boolean remember = Boolean.TRUE.equals(dto.getRememberMe());
        String ip = WebUtils.getIp(request);
        String ua = request.getHeader("User-Agent");

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, dto.getPassword()));
        } catch (DisabledException e) {
            recordLoginLog(username, null, ip, ua, 0, "账号已被禁用");
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        } catch (BadCredentialsException e) {
            recordLoginLog(username, null, ip, ua, 0, "用户名或密码错误");
            throw new BusinessException(ResultCode.LOGIN_ERROR);
        } catch (AuthenticationException e) {
            log.warn("登录失败 username={} reason={}", username, e.getMessage());
            recordLoginLog(username, null, ip, ua, 0, "登录失败");
            throw new BusinessException(ResultCode.LOGIN_ERROR);
        }

        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = jwtUtils.generateToken(loginUser, remember);

        // 更新最后登录信息
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, loginUser.getUserId())
                .set(SysUser::getLastLoginTime, LocalDateTime.now())
                .set(SysUser::getLastLoginIp, ip));

        recordLoginLog(loginUser.getUsername(), loginUser.getUserId(), ip, ua, 1, "登录成功");

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(jwtUtils.getTtlSeconds(remember));
        vo.setRememberMe(remember);
        vo.setUserInfo(buildUserInfo(loginUser));
        vo.setMenus(buildMenus(loginUser.getUserId()));
        return vo;
    }

    /**
     * 登出：把当前 Token 加入黑名单
     */
    public void logout(HttpServletRequest request) {
        String token = jwtUtils.resolveToken(request);
        if (token == null) {
            return;
        }
        try {
            Claims claims = jwtUtils.parse(token);
            tokenBlacklistService.revoke(claims.getId(), claims.getExpiration());
        } catch (Exception e) {
            log.debug("登出时 Token 已失效: {}", e.getMessage());
        }
    }

    /**
     * 当前登录用户信息 + 动态菜单
     */
    public AuthInfoVO info() {
        LoginUser current = SecurityUtils.getLoginUser();
        // 重新加载，保证角色/权限变更后立即生效
        LoginUser user = userDetailsService.loadByUserId(current.getUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        AuthInfoVO vo = new AuthInfoVO();
        vo.setUserInfo(buildUserInfo(user));
        vo.setMenus(buildMenus(user.getUserId()));
        vo.setRoutes(menuService.buildTree(permissionMapper.selectAllMenus()));
        return vo;
    }

    /**
     * 当前用户权限标识（前端按钮级控制使用，仅作展示控制，鉴权仍以后端为准）
     */
    public Map<String, Object> permissions() {
        LoginUser user = SecurityUtils.getLoginUser();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("roles", user.getRoleCodes());
        data.put("roleNames", user.getRoleNames());
        data.put("permissions", user.getPermissions());
        data.put("menus", buildMenus(user.getUserId()));
        return data;
    }

    /**
     * 修改密码：成功后使该用户全部历史 Token 失效
     */
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(String oldPassword, String newPassword) {
        LoginUser current = SecurityUtils.getLoginUser();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "原密码不正确");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "新密码不能与原密码相同");
        }
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(update);
        tokenBlacklistService.invalidateUser(user.getId());
    }

    private UserInfoVO buildUserInfo(LoginUser user) {
        UserInfoVO vo = new UserInfoVO();
        vo.setId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setAvatar(user.getAvatar());
        vo.setDeptName(user.getDeptName());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setStatus(user.getStatus());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setLastLoginIp(user.getLastLoginIp());
        vo.setRoleCodes(user.getRoleCodes());
        vo.setRoleNames(user.getRoleNames());
        vo.setPermissions(user.getPermissions());
        vo.setRoles(user.getRoleCodes().stream().map(code -> {
            RoleVO role = new RoleVO();
            role.setRoleCode(code);
            int idx = user.getRoleCodes().indexOf(code);
            role.setRoleName(idx >= 0 && idx < user.getRoleNames().size() ? user.getRoleNames().get(idx) : code);
            return role;
        }).toList());
        return vo;
    }

    private List<MenuVO> buildMenus(Long userId) {
        List<SysPermission> permissions = permissionMapper.selectByUserId(userId);
        return menuService.buildTree(permissions);
    }

    private void recordLoginLog(String username, Long userId, String ip, String ua, int status, String msg) {
        // 独立事务写入，登录失败回滚时日志仍会保存
        loginLogService.record(username, userId, ip, ua, status, msg);
    }
}
