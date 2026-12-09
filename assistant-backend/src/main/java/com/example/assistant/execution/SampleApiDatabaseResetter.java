package com.example.assistant.execution;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.springframework.stereotype.Component;

@Component
public class SampleApiDatabaseResetter {

    private static final String RESET_SQL =
            "TRUNCATE TABLE auth_sessions, orders, accounts, users, products RESTART IDENTITY CASCADE";

    private final SampleApiProperties properties;

    public SampleApiDatabaseResetter(SampleApiProperties properties) {
        this.properties = properties;
    }

    public void reset() {
        try (Connection connection = DriverManager.getConnection(
                properties.dbUrl(), properties.dbUsername(), properties.dbPassword());
             Statement statement = connection.createStatement()) {
            statement.execute(RESET_SQL);
        } catch (SQLException exception) {
            throw new SampleApiResetException("Could not reset the sample API database", exception);
        }
    }
}
