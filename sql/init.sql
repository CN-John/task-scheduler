-- ============================================================
-- TaskFlow 数据库初始化脚本（MySQL 8）
-- 一次性建库、建全部表，含登录用户表。
--
-- 使用方式：
--   mysql -uroot -p < sql/init.sql
--
-- 说明：
--   1) 本项目不做增量迁移，改表结构就 drop database 后重跑本脚本。
--   2) local profile 的 ddl-auto=update 也能自动建表，本脚本可省略；
--      prod profile 使用 ddl-auto=validate，必须先执行本脚本。
--   3) 默认管理员账号由应用启动时创建（BCrypt 加密），
--      账号密码通过环境变量 TASKFLOW_AUTH_DEFAULT_USERNAME / TASKFLOW_AUTH_DEFAULT_PASSWORD 指定。
-- ============================================================

CREATE DATABASE IF NOT EXISTS task_scheduler DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE task_scheduler;

-- ----------------------------
-- 任务定义
-- ----------------------------
CREATE TABLE IF NOT EXISTS job_definition (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    job_code VARCHAR(64) NOT NULL,
    job_name VARCHAR(128) NOT NULL,
    executor_group VARCHAR(64) NOT NULL,
    executor_handler VARCHAR(128) NOT NULL,
    trigger_type VARCHAR(16) NOT NULL,
    cron VARCHAR(64),
    fixed_delay_ms BIGINT,
    sharding_total INT NOT NULL DEFAULT 1,
    route_strategy VARCHAR(32) NOT NULL,
    timeout_ms BIGINT,
    retry_count INT NOT NULL DEFAULT 0,
    next_trigger_time DATETIME,
    params VARCHAR(2000),
    status TINYINT NOT NULL DEFAULT 1,
    create_by VARCHAR(64),
    create_time DATETIME,
    update_time DATETIME,
    UNIQUE KEY uk_job_code (job_code),
    KEY idx_job_def_trigger (status, next_trigger_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 任务实例
-- ----------------------------
CREATE TABLE IF NOT EXISTS job_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    job_code VARCHAR(64) NOT NULL,
    trigger_time DATETIME NOT NULL,
    sharding_id INT NOT NULL DEFAULT 0,
    sharding_total INT NOT NULL DEFAULT 1,
    executor_address VARCHAR(128),
    status VARCHAR(16) NOT NULL,
    retry_times INT NOT NULL DEFAULT 0,
    error_message VARCHAR(2000),
    start_time DATETIME,
    end_time DATETIME,
    trace_id VARCHAR(64),
    dag_instance_id BIGINT,
    node_code VARCHAR(64),
    UNIQUE KEY uk_job_instance (job_code, trigger_time, sharding_id),
    KEY idx_job_instance_status (status, trigger_time),
    KEY idx_job_instance_dag (dag_instance_id, node_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 执行器注册表
-- ----------------------------
CREATE TABLE IF NOT EXISTS executor_registry (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    executor_group VARCHAR(64) NOT NULL,
    address VARCHAR(128) NOT NULL,
    last_heartbeat DATETIME,
    status VARCHAR(16) NOT NULL,
    UNIQUE KEY uk_executor (executor_group, address)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 执行日志
-- ----------------------------
CREATE TABLE IF NOT EXISTS job_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    instance_id BIGINT,
    log_content VARCHAR(4000),
    log_time DATETIME,
    trace_id VARCHAR(64),
    KEY idx_job_log_instance (instance_id),
    KEY idx_job_log_time (log_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- DAG 定义
-- ----------------------------
CREATE TABLE IF NOT EXISTS dag_definition (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dag_code VARCHAR(64) NOT NULL,
    dag_name VARCHAR(128) NOT NULL,
    description VARCHAR(500),
    status TINYINT NOT NULL DEFAULT 1,
    create_by VARCHAR(64),
    create_time DATETIME,
    update_time DATETIME,
    UNIQUE KEY uk_dag_code (dag_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- DAG 节点
-- ----------------------------
CREATE TABLE IF NOT EXISTS dag_node (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dag_code VARCHAR(64) NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    job_code VARCHAR(64),
    node_type VARCHAR(16) NOT NULL,
    fail_strategy VARCHAR(16),
    condition_expr VARCHAR(500),
    pos_x INT DEFAULT 0,
    pos_y INT DEFAULT 0,
    UNIQUE KEY uk_dag_node (dag_code, node_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- DAG 边
-- ----------------------------
CREATE TABLE IF NOT EXISTS dag_edge (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dag_code VARCHAR(64) NOT NULL,
    from_node VARCHAR(64) NOT NULL,
    to_node VARCHAR(64) NOT NULL,
    condition_expr VARCHAR(500),
    UNIQUE KEY uk_dag_edge (dag_code, from_node, to_node)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- DAG 实例
-- ----------------------------
CREATE TABLE IF NOT EXISTS dag_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dag_code VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    start_time DATETIME,
    end_time DATETIME,
    trace_id VARCHAR(64),
    KEY idx_dag_instance_code (dag_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- DAG 节点实例
-- ----------------------------
CREATE TABLE IF NOT EXISTS dag_node_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dag_instance_id BIGINT NOT NULL,
    dag_code VARCHAR(64) NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    job_instance_id BIGINT,
    message VARCHAR(1000),
    start_time DATETIME,
    end_time DATETIME,
    UNIQUE KEY uk_dag_node_instance (dag_instance_id, node_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 登录用户
-- 默认账号由应用启动时创建；role 决定数据范围：
--   ADMIN 管理员 —— 可管理全部任务、DAG、实例
--   USER  普通用户 —— 只能看到/操作自己创建的任务与 DAG
-- ----------------------------
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password VARCHAR(100) NOT NULL,
    display_name VARCHAR(64),
    role VARCHAR(16) NOT NULL DEFAULT 'USER',
    enabled TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME,
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 手动新增用户：password 必须是 BCrypt 哈希，不要用明文。
-- 生成方式（任选其一）：
--   1) 启动应用后登录并调用修改密码接口（见 README）让系统写入哈希；
--   2) 用 Spring Security 的 BCryptPasswordEncoder.encode("明文") 生成后粘贴到下面。
-- INSERT INTO sys_user (username, password, display_name, role, enabled, create_time)
-- VALUES ('zhangsan', '<BCrypt哈希>', '张三', 'USER', 1, NOW());
-- INSERT INTO sys_user (username, password, display_name, role, enabled, create_time)
-- VALUES ('ops', '<BCrypt哈希>', '运维', 'ADMIN', 1, NOW());
