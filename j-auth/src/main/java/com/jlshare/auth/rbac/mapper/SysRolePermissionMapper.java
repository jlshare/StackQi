package com.jlshare.auth.rbac.mapper;

import com.jlshare.auth.rbac.entity.SysRolePermission;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
public interface SysRolePermissionMapper {

    SysRolePermission selectById(@Param("roleId") long roleId, @Param("permId") long permId);

    int save(SysRolePermission association);

    int deleteById(@Param("roleId") long roleId, @Param("permId") long permId);
}
