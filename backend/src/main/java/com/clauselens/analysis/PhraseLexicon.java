package com.clauselens.analysis;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Loads the editable phrase lists from {@code analysis/phrases.txt}. */
@Component
public class PhraseLexicon {

    private final Map<String, List<String>> sections;

    public PhraseLexicon() {
        this.sections = load();
    }

    public List<String> vagueQualifiers() {
        return sections.getOrDefault("vague", List.of());
    }

    public List<String> unspecifiedReferences() {
        return sections.getOrDefault("unspecified", List.of());
    }

    public List<String> subordinateMarkers() {
        return sections.getOrDefault("subordinate", List.of());
    }

    public List<String> conditionMarkers() {
        return sections.getOrDefault("condition", List.of());
    }

    private static Map<String, List<String>> load() {
        Map<String, List<String>> loaded = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("analysis/phrases.txt").getInputStream(), StandardCharsets.UTF_8))) {
            String current = null;
            String line;
            while ((line = reader.readLine()) != null) {
                String value = line.strip();
                if (value.isEmpty() || value.startsWith("#")) {
                    continue;
                }
                if (value.startsWith("[") && value.endsWith("]")) {
                    current = value.substring(1, value.length() - 1).toLowerCase(Locale.ROOT);
                    loaded.computeIfAbsent(current, key -> new ArrayList<>());
                } else if (current != null) {
                    loaded.get(current).add(value.toLowerCase(Locale.ROOT));
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load analysis/phrases.txt", ex);
        }
        return loaded;
    }
}
