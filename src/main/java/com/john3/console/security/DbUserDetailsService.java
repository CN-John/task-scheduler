package com.john3.console.security;

import com.john3.common.entity.SysUser;
import com.john3.common.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/** 从数据库加载登录用户，交给 Spring Security 校验 */
@Service
@RequiredArgsConstructor
public class DbUserDetailsService implements UserDetailsService {

    private final SysUserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在: " + username));
        boolean enabled = !Integer.valueOf(0).equals(user.getEnabled());
        String role = user.getRole() == null || user.getRole().isBlank()
                ? "USER" : user.getRole().trim().toUpperCase();
        String authority = "ADMIN".equals(role) ? "ROLE_ADMIN" : "ROLE_USER";
        return new User(user.getUsername(), user.getPassword(), enabled, true, true, true,
                List.of(new SimpleGrantedAuthority(authority)));
    }
}
