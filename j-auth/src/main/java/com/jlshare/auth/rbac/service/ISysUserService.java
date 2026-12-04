package com.jlshare.auth.rbac.service;

import com.jlshare.auth.rbac.entity.SysUser;
import com.baomidou.mybatisplus.spring.service.IService;
import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author jlshare
 * @since 2026-12-01
 */
public interface ISysUserService extends IService<SysUser> {

    UserAllRoleAndPermission getUserAllRoleAndPermission(Long userId);

}
