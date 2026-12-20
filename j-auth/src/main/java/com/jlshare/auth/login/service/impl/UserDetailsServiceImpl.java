package com.jlshare.auth.login.service.impl;

import com.jlshare.auth.login.bean.LoginUser;
import com.jlshare.auth.rbac.entity.SysUser;
import com.jlshare.auth.rbac.service.ISysUserService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;


@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final ISysUserService sysUserService;

    public UserDetailsServiceImpl(ISysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }


    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

        // 1. 根据登录名查询正常用户
        SysUser sysUser = sysUserService.lambdaQuery()
                .eq(SysUser::getUserName, username)
                .eq(SysUser::getDelFlag, 0)
                .one();

        // 2. 用户不存在或已删除
        if (sysUser == null) {
            throw new UsernameNotFoundException("用户不存在");
        }

        // 3. 转换为 Spring Security 认识的用户
        return new LoginUser(sysUser);

    }
}
