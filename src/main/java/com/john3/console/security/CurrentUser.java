package com.john3.console.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** 从 SecurityContext 读取当前登录用户，供管理台做数据范围过滤与归属校验 */
@Component
public class CurrentUser {

    /** 当前用户名；未登录返回 null */
    public String username() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return null;
        }
        return auth.getName();
    }

    /** 必须是已登录用户，否则抛出认证异常 */
    public String requireUsername() {
        String username = username();
        if (username == null) {
            throw new org.springframework.security.authentication.InsufficientAuthenticationException("未登录");
        }
        return username;
    }

    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
    }

    /**
     * 校验资源归属：管理员放行；普通用户仅当资源属于自己时放行。
     *
     * @param owner 资源创建人 username
     */
    public void requireOwner(String owner) {
        if (isAdmin()) return;
        String username = requireUsername();
        if (!username.equals(owner)) {
            throw new AccessDeniedException("无权操作该资源");
        }
    }

    /** 判断当前用户是否可见某个归属的资源 */
    public boolean canSee(String owner) {
        return isAdmin() || username() != null && username().equals(owner);
    }

    /** 当前用户的角色标识，用于 /auth/me 返回 */
    public String role() {
        return isAdmin() ? "ADMIN" : "USER";
    }
}
