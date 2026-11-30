package com.clauselens.analysis;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Common English words from the FrequencyWords list (MIT licence, see docs/DECISIONS.md), reduced to
 * the top 4,000 alphabetic tokens. Used only for the difficult-word ratio.
 */
@Component
public class CommonWordList {

    private final Set<String> words;

    public CommonWordList() {
        this.words = load();
    }

    public boolean contains(String word) {
        return word != null && words.contains(word.toLowerCase(Locale.ROOT));
    }

    public int size() {
        return words.size();
    }

    private static Set<String> load() {
        Set<String> loaded = new HashSet<>(5000);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("nlp/common-words.txt").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String value = line.strip().toLowerCase(Locale.ROOT);
                if (!value.isEmpty()) {
                    loaded.add(value);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load nlp/common-words.txt", ex);
        }
        return Set.copyOf(loaded);
    }
}
