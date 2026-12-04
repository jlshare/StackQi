package com.jlshare.auth.rbac.service.impl;

import com.jlshare.auth.rbac.entity.SysUser;
import com.jlshare.auth.rbac.mapper.SysUserMapper;
import com.jlshare.auth.rbac.service.ISysUserService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author jlshare
 * @since 2026-12-01
 */
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements ISysUserService {

    private final SysUserMapper sysUserMapper;

    public SysUserServiceImpl(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    public UserAllRoleAndPermission getUserAllRoleAndPermission(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null ");
        }
        return  sysUserMapper.getUserAllRolesAndPermissions(userId);
    }
}
