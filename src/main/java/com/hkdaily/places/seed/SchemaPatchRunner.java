package com.hkdaily.places.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

/**
 * One-off schema patch: Hibernate ddl-auto=update never changes the type of an
 * existing column, so image_url going from varchar(255) to TEXT needs manual DDL.
 * <p>
 * Idempotent: if the column is already TEXT, the ALTER is a no-op.
 * Runs before all seeders (@Order(-1)).
 */
@Component
@Order(-1)
public class SchemaPatchRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaPatchRunner.class);

    private final DataSource dataSource;

    public SchemaPatchRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(String... args) {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE places ALTER COLUMN image_url TYPE TEXT");
            log.info("SchemaPatch: places.image_url -> TEXT (ok)");
        } catch (Exception e) {
            log.warn("SchemaPatch: image_url alter skipped/failed: {}", e.getMessage());
        }
    }
}
