package com.john3.console.security;

import com.john3.common.entity.SysUser;
import com.john3.common.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** 首次启动时创建默认管理员；同名用户已存在时不覆盖，账号密码可用环境变量覆盖 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultUserInitializer implements ApplicationRunner {

    private final SysUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${taskflow.auth.default-username:admin}")
    private String defaultUsername;

    @Value("${taskflow.auth.default-password:CHANGE_ME}")
    private String defaultPassword;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByUsername(defaultUsername).isPresent()) {
            return;
        }
        SysUser user = new SysUser();
        user.setUsername(defaultUsername);
        user.setPassword(passwordEncoder.encode(defaultPassword));
        user.setDisplayName("系统管理员");
        user.setRole("ADMIN");
        user.setEnabled(1);
        userRepository.save(user);
        log.info("已创建默认管理员账号 {}（请尽快修改密码）", defaultUsername);
    }
}
