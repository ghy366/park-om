package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限 Mapper
 */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    /**
     * 查询用户通过角色获得的全部权限（去重，只取启用状态）
     * 这是 RBAC 的核心查询：user -> user_role -> role_permission -> permission
     */
    @Select("""
            SELECT DISTINCT p.* FROM sys_permission p
            JOIN sys_role_permission rp ON rp.permission_id = p.id
            JOIN sys_user_role ur ON ur.role_id = rp.role_id
            JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1
            WHERE ur.user_id = #{userId} AND p.status = 1
            ORDER BY p.parent_id, p.sort, p.id
            """)
    List<SysPermission> selectByUserId(@Param("userId") Long userId);

    /**
     * 查询某角色拥有的权限（角色权限配置页使用）
     */
    @Select("""
            SELECT p.* FROM sys_permission p
            JOIN sys_role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_id = #{roleId} AND p.status = 1
            ORDER BY p.parent_id, p.sort, p.id
            """)
    List<SysPermission> selectByRoleId(@Param("roleId") Long roleId);

    /**
     * 查询全部可显示的目录与菜单，用于前端注册全量路由。
     * 侧边栏仍然只按用户权限返回，路由是否可进由前端守卫 + 后端接口双重校验。
     */
    @Select("""
            SELECT p.* FROM sys_permission p
            WHERE p.status = 1 AND p.perm_type IN (1, 2) AND p.visible = 1
            ORDER BY p.parent_id, p.sort, p.id
            """)
    List<SysPermission> selectAllMenus();
}
