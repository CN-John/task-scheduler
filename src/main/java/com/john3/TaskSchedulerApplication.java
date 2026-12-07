package com.john3;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 单体应用启动类。
 *
 * <p>放在 com.john3 根包，Spring Boot 默认扫描该包及所有子包，
 * 因此 component / JPA repository / entity 都能被自动发现，无需额外指定 basePackages。
 */
@EnableScheduling
@SpringBootApplication
public class TaskSchedulerApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaskSchedulerApplication.class, args);
    }
}
