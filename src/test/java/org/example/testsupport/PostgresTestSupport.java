package org.example.testsupport;

import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Properties;

public final class PostgresTestSupport {
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("task_project_test")
            .withUsername("task_project")
            .withPassword("task_project");

    private PostgresTestSupport() {
    }

    public static Properties hibernateSettings() {
        POSTGRES.start();

        Properties settings = new Properties();
        settings.put("hibernate.connection.driver_class", "org.postgresql.Driver");
        settings.put("hibernate.connection.url", POSTGRES.getJdbcUrl());
        settings.put("hibernate.connection.username", POSTGRES.getUsername());
        settings.put("hibernate.connection.password", POSTGRES.getPassword());
        settings.put("hibernate.hbm2ddl.auto", "create-drop");
        settings.put("hibernate.show_sql", "false");
        return settings;
    }
}
