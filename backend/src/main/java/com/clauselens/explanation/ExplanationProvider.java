package com.clauselens.explanation;

/**
 * Boundary for explanation methods. The baseline is rule-based; an LLM provider can implement this
 * same interface later without changing storage or the API. Only providers selected by configuration
 * are persisted, and {@link ExplanationResult#generatedBy()} records which one produced a result.
 */
public interface ExplanationProvider {

    ExplanationResult explain(ExplanationContext context);

    String id();
}
