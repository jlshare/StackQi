package com.jlshare.auth.rbac.service.impl;

import com.jlshare.auth.rbac.entity.SysRolePermission;
import com.jlshare.auth.rbac.mapper.SysRolePermissionMapper;
import com.jlshare.auth.rbac.service.ISysRolePermissionService;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
@Service
public class SysRolePermissionServiceImpl implements ISysRolePermissionService {

    private final SysRolePermissionMapper mapper;

    public SysRolePermissionServiceImpl(SysRolePermissionMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SysRolePermission getById(long roleId, long permId) {
        return mapper.selectById(roleId, permId);
    }

    @Override
    public boolean save(SysRolePermission association) {
        return mapper.save(association) > 0;
    }

    @Override
    public boolean removeById(long roleId, long permId) {
        return mapper.deleteById(roleId, permId) > 0;
    }
}
