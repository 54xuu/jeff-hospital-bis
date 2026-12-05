package com.jeff.bis.framework.migration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 受控迁移器装配。
 */
@Configuration
@EnableConfigurationProperties(BisMigrationProperties.class)
public class MigrationConfig {

    @Bean
    public MigrationScriptLoader migrationScriptLoader() {
        return new MigrationScriptLoader();
    }

    @Bean
    public SchemaVersionRepository schemaVersionRepository() {
        return new SchemaVersionRepository();
    }

    @Bean
    public DatabaseMigrator databaseMigrator(BisMigrationProperties properties,
                                             MigrationScriptLoader migrationScriptLoader,
                                             SchemaVersionRepository schemaVersionRepository) {
        return new DatabaseMigrator(properties, migrationScriptLoader, schemaVersionRepository);
    }
}
