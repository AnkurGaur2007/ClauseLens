package com.clauselens.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Fills the legal-term dictionary in the embedded dev database.
 *
 * <p>PostgreSQL receives the dictionary from Flyway migrations V2 and V4. The {@code dev} profile
 * turns Flyway off because its migrations are PostgreSQL-specific, so this runner replays those two
 * seed statements once, when the table is empty. Only the JSON cast differs: PostgreSQL's
 * {@code ::jsonb} becomes H2's {@code FORMAT JSON}. Keeping a single source for the vocabulary
 * means the dev app cannot drift from the deployed one.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private static final List<String> SEED_MIGRATIONS = List.of(
            "db/migration/V2__seed_legal_terms.sql",
            "db/migration/V4__expand_legal_terms.sql");

    private final JdbcTemplate jdbcTemplate;

    public DevDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        Integer existing = jdbcTemplate.queryForObject("select count(*) from legal_term", Integer.class);
        if (existing != null && existing > 0) {
            log.info("Dev dictionary already holds {} terms; seed skipped.", existing);
            return;
        }
        // Hibernate generates these columns without database defaults, and the seed omits them.
        jdbcTemplate.execute("alter table legal_term alter column id set default random_uuid()");
        jdbcTemplate.execute("alter table legal_term alter column created_at set default current_timestamp");
        jdbcTemplate.execute("alter table legal_term alter column updated_at set default current_timestamp");
        for (String migration : SEED_MIGRATIONS) {
            jdbcTemplate.execute(readSeed(migration));
        }
        log.info("Dev dictionary seeded with {} terms from the PostgreSQL migrations.",
                jdbcTemplate.queryForObject("select count(*) from legal_term", Integer.class));
    }

    static String readSeed(String classpathResource) throws IOException {
        try (InputStream in = new ClassPathResource(classpathResource).getInputStream()) {
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder withoutComments = new StringBuilder(sql.length());
            for (String line : sql.split("\\R")) {
                if (!line.stripLeading().startsWith("--")) {
                    withoutComments.append(line).append('\n');
                }
            }
            return withoutComments.toString().replace("::jsonb", " format json");
        }
    }
}
