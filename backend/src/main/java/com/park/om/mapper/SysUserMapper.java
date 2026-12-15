package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户 Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 包含已逻辑删除记录的账号计数，用于给出更准确的重复提示
     */
    @Select("SELECT COUNT(*) FROM sys_user WHERE username = #{username}")
    int countByUsernameIgnoreLogicDelete(@Param("username") String username);

    /**
     * 判断用户是否拥有运维工程师角色
     */
    @Select("SELECT COUNT(*) FROM sys_user_role ur "
            + "JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'ENGINEER' AND r.deleted = 0 "
            + "WHERE ur.user_id = #{userId}")
    int countEngineerRole(@Param("userId") Long userId);

    /** 按角色编码查启用用户ID（管理类告警按角色推送） */
    @Select("""
            SELECT DISTINCT u.id FROM sys_user u
            JOIN sys_user_role ur ON ur.user_id = u.id
            JOIN sys_role r ON r.id = ur.role_id AND r.role_code = #{roleCode} AND r.deleted = 0
            WHERE u.status = 1 AND u.deleted = 0
            """)
    List<Long> selectUserIdsByRole(@Param("roleCode") String roleCode);

    @Select("SELECT id FROM sys_user WHERE status = 1 AND deleted = 0")
    List<Long> selectEnabledUserIds();

    /** 系统自动操作使用的管理员账号（启用状态，取 ID 最小） */
    @Select("""
            SELECT u.* FROM sys_user u
            JOIN sys_user_role ur ON ur.user_id = u.id
            JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'ADMIN' AND r.deleted = 0
            WHERE u.status = 1 AND u.deleted = 0
            ORDER BY u.id LIMIT 1
            """)
    SysUser selectFirstAdmin();
}
