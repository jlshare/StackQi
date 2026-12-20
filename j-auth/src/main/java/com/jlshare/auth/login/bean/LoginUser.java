package com.jlshare.auth.login.bean;

import com.jlshare.auth.rbac.entity.SysUser;
import org.springframework.security.core.userdetails.User;
import java.util.List;

public class LoginUser extends User {


    private final Long userId;

    public LoginUser(SysUser sysUser) {
        super(
                sysUser.getUserName(),
                sysUser.getPasswordHash(),
                List.of()
        );

        this.userId = sysUser.getUserId();
    }

    public Long getUserId() {
        return userId;
    }



}
