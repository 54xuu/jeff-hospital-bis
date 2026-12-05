package com.jeff.bis;

import com.jeff.bis.framework.store.BisStoreProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.util.StringUtils;

/**
 * BIS 后端唯一启动入口：单进程加载框架与全部业务模块。
 *
 * <p>环境变量 {@code BIS_STORE_TYPE=memory} 时额外激活 {@code store-memory} 配置档：
 * 排除 Redis 自动配置、缓存改为进程内实现。存储类型本身在配置 {@code bis.store.type} 中校验。
 */
@SpringBootApplication
public class BisServerApplication {

    /** 内存模式的配置档名称 */
    public static final String STORE_MEMORY_PROFILE = "store-memory";

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(BisServerApplication.class);
        String storeType = System.getenv("BIS_STORE_TYPE");
        if (StringUtils.hasText(storeType) && BisStoreProperties.MEMORY.equalsIgnoreCase(storeType.trim())) {
            application.setAdditionalProfiles(STORE_MEMORY_PROFILE);
        }
        application.run(args);
    }
}
