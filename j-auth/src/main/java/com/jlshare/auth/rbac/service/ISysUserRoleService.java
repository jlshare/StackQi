package com.jlshare.auth.rbac.service;

import com.jlshare.auth.rbac.entity.SysUserRole;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
public interface ISysUserRoleService {

    SysUserRole getById(long userId, long roleId);

    boolean save(SysUserRole association);

    boolean removeById(long userId, long roleId);
}
