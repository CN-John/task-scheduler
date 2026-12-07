package com.john3.console.controller;

import com.john3.api.dto.ApiResponse;
import com.john3.common.entity.SysUser;
import com.john3.common.repository.SysUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 登录鉴权接口，认证由 Spring Security 的 AuthenticationManager 完成 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SysUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.john3.console.security.CurrentUser currentUser;

    @PostMapping("/login")
    public ApiResponse<?> login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (AuthenticationException e) {
            return ApiResponse.fail("用户名或密码错误，或账号已禁用");
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        HttpSession session = httpRequest.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        SysUser user = userRepository.findByUsername(request.getUsername()).orElse(null);
        return ApiResponse.ok(Map.of(
                "username", request.getUsername(),
                "displayName", user == null || user.getDisplayName() == null
                        ? request.getUsername() : user.getDisplayName(),
                "role", currentUser.role()));
    }

    /** 修改当前用户密码；成功后旧 Session 失效，需重新登录 */
    @PostMapping("/password")
    public ApiResponse<?> changePassword(@RequestBody PasswordRequest request,
                                         HttpServletRequest httpRequest) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ApiResponse.fail("未登录");
        }
        String username = authentication.getName();
        SysUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + username));
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            return ApiResponse.fail("原密码错误");
        }
        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            return ApiResponse.fail("新密码长度不能少于 6 位");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        SecurityContextHolder.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<?> me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ApiResponse.fail("未登录");
        }
        String username = authentication.getName();
        SysUser user = userRepository.findByUsername(username).orElse(null);
        return ApiResponse.ok(Map.of(
                "username", username,
                "displayName", user == null || user.getDisplayName() == null
                        ? username : user.getDisplayName(),
                "role", currentUser.role()));
    }

    @Data
    @AllArgsConstructor
    public static class LoginRequest {
        private String username;
        private String password;
    }

    @Data
    @AllArgsConstructor
    public static class PasswordRequest {
        private String oldPassword;
        private String newPassword;
    }
}
