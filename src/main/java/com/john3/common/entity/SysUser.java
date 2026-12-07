package com.john3.common.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 管理台登录用户 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "sys_user")
public class SysUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true, length = 64)
    private String username;

    /** BCrypt 加密后的密码 */
    @Column(name = "password", nullable = false, length = 100)
    private String password;

    @Column(name = "display_name", length = 64)
    private String displayName;

    /** ADMIN 管理员（可管理全部资源）/ USER 普通用户（仅管理自己创建的资源） */
    @Column(name = "role", nullable = false, length = 16, columnDefinition = "varchar(16) NOT NULL DEFAULT 'USER'")
    private String role = "USER";

    /** 1 启用 / 0 禁用 */
    @Column(name = "enabled", nullable = false)
    private Integer enabled = 1;

    @Column(name = "create_time", updatable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
        if (enabled == null) enabled = 1;
        if (role == null || role.isBlank()) role = "USER";
    }
}
