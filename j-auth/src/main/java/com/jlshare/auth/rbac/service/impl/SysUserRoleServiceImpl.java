package com.jlshare.auth.rbac.service.impl;

import com.jlshare.auth.rbac.entity.SysUserRole;
import com.jlshare.auth.rbac.mapper.SysUserRoleMapper;
import com.jlshare.auth.rbac.service.ISysUserRoleService;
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
public class SysUserRoleServiceImpl implements ISysUserRoleService {

    private final SysUserRoleMapper mapper;

    public SysUserRoleServiceImpl(SysUserRoleMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SysUserRole getById(long userId, long roleId) {
        return mapper.selectById(userId, roleId);
    }

    @Override
    public boolean save(SysUserRole association) {
        return mapper.save(association) > 0;
    }

    @Override
    public boolean removeById(long userId, long roleId) {
        return mapper.deleteById(userId, roleId) > 0;
    }
}
