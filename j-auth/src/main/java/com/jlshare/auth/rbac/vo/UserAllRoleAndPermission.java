package com.jlshare.auth.rbac.vo;

import java.util.Set;

public class UserAllRoleAndPermission {

    private Long userId;

    private Set<String> activeRoles;

    private Set<String> activePermissions;

    public UserAllRoleAndPermission() {
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Set<String> getActiveRoles() {
        return activeRoles;
    }

    public void setActiveRoles(Set<String> activeRoles) {
        this.activeRoles = activeRoles;
    }

    public Set<String> getActivePermissions() {
        return activePermissions;
    }

    public void setActivePermissions(Set<String> activePermissions) {
        this.activePermissions = activePermissions;
    }

    public UserAllRoleAndPermission(Long userId, Set<String> activeRoles, Set<String> activePermissions) {
        this.userId = userId;
        this.activeRoles = activeRoles;
        this.activePermissions = activePermissions;
    }
}
