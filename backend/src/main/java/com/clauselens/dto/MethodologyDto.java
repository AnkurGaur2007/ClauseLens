package com.clauselens.dto;

import java.util.List;

public record MethodologyDto(
        String configVersion,
        String methodName,
        String summary,
        List<Indicator> indicators,
        Bands bands,
        List<String> formulas,
        List<String> limitations,
        List<String> disclaimers) {

    public record Indicator(String name, String description, double weight, double floor, double ceiling) {
    }

    public record Bands(double lowMax, double moderateMax) {
    }
}
