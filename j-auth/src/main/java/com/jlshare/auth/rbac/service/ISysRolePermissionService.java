package com.jlshare.auth.rbac.service;

import com.jlshare.auth.rbac.entity.SysRolePermission;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
public interface ISysRolePermissionService {

    SysRolePermission getById(long roleId, long permId);

    boolean save(SysRolePermission association);

    boolean removeById(long roleId, long permId);
}
