package com.jeff.bis.framework.migration;

/**
 * 数据库迁移异常。抛出后应用启动失败，保留现场。
 */
public class MigrationException extends RuntimeException {

    public MigrationException(String message) {
        super(message);
    }

    public MigrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
