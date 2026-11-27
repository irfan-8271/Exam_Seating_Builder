package com.examseating.config;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Startup migration to drop legacy single-institution unique constraints that prevent
 * true multi-roster architecture.
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class DatabaseMigrationRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationRunner.class);

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        dropIndexIfExists("student_identity_schemes", "uk_identity_scheme_institution");
    }

    private void dropIndexIfExists(String tableName, String indexName) {
        try {
            jdbcTemplate.execute("ALTER TABLE " + tableName + " DROP INDEX " + indexName);
            log.info("Dropped legacy index '{}' from table '{}' for multi-roster support", indexName, tableName);
        } catch (Exception ex) {
            // Index already dropped or not supported by DB dialect (e.g. H2 in-memory test)
            log.debug("Index '{}' on table '{}' does not exist or already dropped: {}", indexName, tableName, ex.getMessage());
        }
    }
}
