package com.jeff.bis.system.job;

import com.jeff.bis.framework.migration.BisMigrationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * 用迁移账号执行需要 DDL 或受限 DML 的运维任务。
 *
 * <p>应用运行账号对审计表只有 SELECT / INSERT（G3 的最小权限矩阵），清理历史审计必须用迁移账号。
 * 连接参数取自 {@code bis.migration.*}，与迁移器同源，不额外保存口令。
 */
@Component
@EnableConfigurationProperties(BisMigrationProperties.class)
public class MigrationJdbc {

    private final BisMigrationProperties properties;

    public MigrationJdbc(BisMigrationProperties properties) {
        this.properties = properties;
    }

    /**
     * 打开一个迁移账号连接；调用方负责关闭。
     */
    public Connection open() throws SQLException {
        return DriverManager.getConnection(properties.getUrl(), properties.getUsername(), properties.getPassword());
    }
}
