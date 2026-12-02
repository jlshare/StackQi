package com.jlshare.auth.rbac.mapper;

import com.jlshare.auth.rbac.entity.SysUserRole;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
public interface SysUserRoleMapper {

    SysUserRole selectById(@Param("userId") long userId, @Param("roleId") long roleId);

    int save(SysUserRole association);

    int deleteById(@Param("userId") long userId, @Param("roleId") long roleId);
}
