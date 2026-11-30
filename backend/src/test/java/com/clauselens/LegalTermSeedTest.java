package com.clauselens;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The PostgreSQL seed cannot run on H2, so its content is also checked statically here. */
class LegalTermSeedTest {

    @Test
    void migrationsSeedAtLeastSixtyDictionaryEntries() throws IOException {
        String v2 = read("db/migration/V2__seed_legal_terms.sql");
        String v4 = read("db/migration/V4__expand_legal_terms.sql");

        int rows = countRows(v2) + countRows(v4);
        assertThat(rows).isGreaterThanOrEqualTo(60);
        String combined = (v2 + v4).toLowerCase();
        for (String required : new String[]{
                "indemnification", "hereinafter", "notwithstanding", "heretofore", "liability",
                "jurisdiction", "arbitration", "waiver", "breach", "severability", "force majeure",
                "termination", "confidentiality", "assignment"}) {
            assertThat(combined).contains(required);
        }
    }

    private static int countRows(String sql) {
        Matcher matcher = Pattern.compile("(?m)^\\s*\\('").matcher(sql);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static String read(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
