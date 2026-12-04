package com.jlshare.auth.rbac.mapper;

import com.jlshare.auth.rbac.entity.SysUser;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author jlshare
 * @since 2026-12-01
 */
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 根据 userid，查询有效的用户， 取出所有有效的 角色key 和 权限key
     * @param userId 用户id
     * @return UserAllRoleAndPermission
     */
    UserAllRoleAndPermission getUserAllRolesAndPermissions(@Param("userId") Long userId);


}
