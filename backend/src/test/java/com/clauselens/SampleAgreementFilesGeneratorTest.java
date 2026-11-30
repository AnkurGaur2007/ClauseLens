package com.clauselens;

import com.clauselens.support.SampleDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Opt-in generator for the committed sample corpus:
 * {@code ./mvnw -Dtest=SampleAgreementFilesGeneratorTest -Dclauselens.generateSamples=true test}
 * The .txt sources are authoritative; the PDF/DOCX files are produced here and committed.
 */
@EnabledIfSystemProperty(named = "clauselens.generateSamples", matches = "true")
class SampleAgreementFilesGeneratorTest {

    private static final Path SAMPLES = Path.of("..", "samples");

    @Test
    void regeneratePdfAndDocxSamples() throws IOException {
        Files.createDirectories(SAMPLES);
        for (String name : List.of("rental-agreement", "employment-contract",
                "software-terms", "plain-language-control")) {
            Path txt = SAMPLES.resolve(name + ".txt");
            String text = Files.readString(txt);
            Files.write(SAMPLES.resolve(name + ".docx"), SampleDocuments.docx(text.split("\n", -1)));
            Files.write(SAMPLES.resolve(name + ".pdf"), SampleDocuments.pdf(pages(text)));
            assertThat(Files.size(SAMPLES.resolve(name + ".pdf"))).isPositive();
            assertThat(Files.size(SAMPLES.resolve(name + ".docx"))).isPositive();
        }
    }

    private static String[] pages(String text) {
        String[] lines = text.split("\n", -1);
        List<String> pages = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int count = 0;
        for (String line : lines) {
            if (count >= 36) {
                pages.add(current.toString());
                current = new StringBuilder();
                count = 0;
            }
            current.append(line).append('\n');
            count++;
        }
        pages.add(current.toString());
        return pages.toArray(String[]::new);
    }
}
