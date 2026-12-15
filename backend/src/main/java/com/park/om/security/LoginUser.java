package com.park.om.security;

import com.park.om.entity.SysPermission;
import com.park.om.entity.SysRole;
import com.park.om.entity.SysUser;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 登录用户主体：承载用户基本信息、角色、权限，供 Spring Security 鉴权使用
 */
@Getter
public class LoginUser implements UserDetails {

    private final Long userId;

    private final String username;

    @JsonIgnore
    private final String password;

    private final String realName;

    private final String avatar;

    private final String deptName;

    private final String phone;

    private final String email;

    private final Integer status;

    private final LocalDateTime lastLoginTime;

    private final String lastLoginIp;

    private final List<String> roleCodes;

    private final List<String> roleNames;

    private final Set<String> permissions;

    @JsonIgnore
    private final Collection<GrantedAuthority> authorities;

    public LoginUser(SysUser user, List<SysRole> roles, List<SysPermission> permissions) {
        this.userId = user.getId();
        this.username = user.getUsername();
        this.password = user.getPassword();
        this.realName = user.getRealName();
        this.avatar = user.getAvatar();
        this.deptName = user.getDeptName();
        this.phone = user.getPhone();
        this.email = user.getEmail();
        this.status = user.getStatus();
        this.lastLoginTime = user.getLastLoginTime();
        this.lastLoginIp = user.getLastLoginIp();

        this.roleCodes = roles.stream().map(SysRole::getRoleCode).collect(Collectors.toList());
        this.roleNames = roles.stream().map(SysRole::getRoleName).collect(Collectors.toList());

        Set<String> permCodes = permissions.stream()
                .map(SysPermission::getPermCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        this.permissions = permCodes;

        List<GrantedAuthority> auths = new ArrayList<>();
        permCodes.forEach(code -> auths.add(new SimpleGrantedAuthority(code)));
        roles.forEach(role -> auths.add(new SimpleGrantedAuthority("ROLE_" + role.getRoleCode())));
        this.authorities = auths;
    }

    public boolean hasRole(String roleCode) {
        return roleCodes.contains(roleCode);
    }

    public boolean isAdmin() {
        return roleCodes.contains("ADMIN");
    }

    public boolean isManager() {
        return roleCodes.contains("MANAGER");
    }

    public boolean isEngineer() {
        return roleCodes.contains("ENGINEER");
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status != null && status == 1;
    }
}
