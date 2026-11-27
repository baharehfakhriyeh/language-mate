package com.fkhr.languagemate.infrastructure.persistence.migration.integration;

import com.fkhr.languagemate.LanguageMateApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = LanguageMateApplication.class)
@ActiveProfiles({"local", "postgres-test"})
@EnabledIfSystemProperty(named = "languagemate.postgres.integration", matches = "true")
class FlywayMigrationIntegrationTest {

    private static final String TEST_DATABASE_NAME = "language_mate_test";
    private static final String TEST_SCHEMA = "languagemate_test";
    private static final List<String> APPLICATION_TABLES = List.of(
            "language", "word_type", "document", "document_analysis", "vocabulary",
            "vocabulary_embedding", "grammar", "grammar_embedding", "document_chunk", "settings");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void cleanSchemaMigratesSeedsReferenceRowsAndPassesHibernateValidation() throws SQLException {
        String jdbcUrl;
        try (var connection = dataSource.getConnection()) {
            jdbcUrl = connection.getMetaData().getURL();
        }
        assertEquals(TEST_DATABASE_NAME, databaseName(jdbcUrl),
                "Migration clean is permitted only in the dedicated language_mate_test database.");
        assertTrue(Pattern.matches("[a-z][a-z0-9_]*", TEST_SCHEMA));
        assertTrue(Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'vector')", Boolean.class)),
                "A PostgreSQL administrator must enable pgvector in language_mate_test before running integration tests.");

        Flyway migrationRunner = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .schemas(TEST_SCHEMA)
                .defaultSchema(TEST_SCHEMA)
                .createSchemas(true)
                .cleanDisabled(false)
                .load();
        migrationRunner.clean();
        assertEquals(1, migrationRunner.migrate().migrationsExecuted);
        assertEquals("1", migrationRunner.info().current().getVersion().getVersion());

        NamedParameterJdbcTemplate namedJdbcTemplate = new NamedParameterJdbcTemplate(jdbcTemplate);
        assertEquals(APPLICATION_TABLES.size(), namedJdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = :schema AND table_type = 'BASE TABLE' "
                        + "AND table_name IN (:tableNames)",
                new MapSqlParameterSource().addValue("schema", TEST_SCHEMA).addValue("tableNames", APPLICATION_TABLES),
                Integer.class));
        assertEquals(List.of("1:de", "2:en"), jdbcTemplate.query(
                "SELECT id || ':' || code FROM language ORDER BY id", (row, rowNumber) -> row.getString(1)));
        assertEquals(List.of("NOUN", "VERB", "ADJECTIVE", "ADVERB", "EXPRESSION"), jdbcTemplate.query(
                "SELECT name FROM word_type ORDER BY id", (row, rowNumber) -> row.getString(1)));
        assertEquals(List.of(3072, 3072, 3072), List.of(
                vectorDimensions("vocabulary_embedding"), vectorDimensions("grammar_embedding"),
                vectorDimensions("document_chunk")));

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(LanguageMateApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=validate",
                        "spring.jpa.properties.hibernate.default_schema=" + TEST_SCHEMA,
                        "spring.datasource.hikari.connection-init-sql=SET search_path TO " + TEST_SCHEMA + ", public",
                        "spring.ai.mcp.server.stdio=false", "spring.main.banner-mode=off")
                .run()) {
            assertTrue(context.isActive());
            assertTrue(List.of(context.getBean(Environment.class).getDefaultProfiles()).contains("local"),
                    "The local profile must be the default when no active profile is supplied.");
        }
    }

    private String databaseName(String jdbcUrl) {
        if (!jdbcUrl.startsWith("jdbc:postgresql://")) {
            throw new IllegalArgumentException("Configured datasource must use PostgreSQL.");
        }
        String databaseAndOptions = jdbcUrl.substring(jdbcUrl.lastIndexOf('/') + 1);
        return databaseAndOptions.split("[?;]", 2)[0];
    }

    private int vectorDimensions(String table) {
        return jdbcTemplate.queryForObject(
                "SELECT atttypmod FROM pg_attribute WHERE attrelid = to_regclass(?) "
                        + "AND attname = 'embedding' AND NOT attisdropped",
                Integer.class, TEST_SCHEMA + "." + table);
    }
}
