package com.coupletstudio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 启动联集后端并开启定时任务，创作和举报复核由后台工作线程领取。 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
public class CoupletStudioApplication {

    public static void main(String[] args) {
        SpringApplication.run(CoupletStudioApplication.class, args);
    }
}
