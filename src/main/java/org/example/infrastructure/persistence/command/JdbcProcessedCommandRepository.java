package org.example.infrastructure.persistence.command;

import org.example.application.command.ProcessedCommandRepository;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Repository
public class JdbcProcessedCommandRepository implements ProcessedCommandRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final static String SQL_INSERT_COMMAND = """
                INSERT INTO processed_commands (command_id)
                VALUES (:commandId)
                ON CONFLICT DO NOTHING
                """;

    public JdbcProcessedCommandRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(
                jdbcTemplate,
                "jdbcTemplate"
        );
    }

    @Override
    public boolean tryRegister(UUID commandId) {
        Objects.requireNonNull(commandId, "commandId");

        return jdbcTemplate.update(SQL_INSERT_COMMAND, Map.of("commandId", commandId)) == 1;
    }
}
