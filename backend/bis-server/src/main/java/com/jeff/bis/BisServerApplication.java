package com.jeff.bis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * BIS 后端唯一启动入口：单进程加载框架与全部业务模块。
 */
@SpringBootApplication
public class BisServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(BisServerApplication.class, args);
    }
}
