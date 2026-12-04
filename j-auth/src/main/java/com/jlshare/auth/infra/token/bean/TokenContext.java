package com.jlshare.auth.infra.token.bean;

import com.jlshare.auth.rbac.vo.UserAllRoleAndPermission;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

@Schema(description = "经过鉴权之后的上下文")
public class TokenContext {

    @Schema(description = "token唯一编号jti，供后续多会话管理，以及剔除会话使用")
    private  String tokenId;

    @Schema(description = "稳定身份标识，例如userId")
    private  String subject;

    @Schema(description = "签发时间，毫秒时间戳")
    private  long issuedAt;

    @Schema(description = "失效时间，毫秒时间戳")
    private  long expiresAt;

    @Schema(description = "当前身份已启用的角色编码集合")
    private  Set<String> roles;

    @Schema(description = "当前身份已启用的权限编码集合")
    private Set<String> perms;

    public TokenContext(String tokenId, String subject, long issuedAt, long expiresAt, Set<String> roles, Set<String> perms) {
        this.tokenId = tokenId;
        this.subject = subject;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
        setRoles(roles);
        setPerms(perms);
    }

    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public long getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(long issuedAt) {
        this.issuedAt = issuedAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles == null ? Set.of() : roles;
    }

    public Set<String> getPerms() {
        return perms;
    }

    public void setPerms(Set<String> perms) {
        this.perms = perms == null ? Set.of() : perms;
    }

    public void putRoleAndPerm(UserAllRoleAndPermission userAuthorities) {
        setRoles(userAuthorities.getActiveRoles());
        setPerms(userAuthorities.getActivePermissions());
    }
}
