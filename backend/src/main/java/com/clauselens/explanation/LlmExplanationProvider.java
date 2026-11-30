package com.clauselens.explanation;

/**
 * Future LLM-backed explanation boundary. Intentionally unimplemented and disabled by default: the
 * baseline needs no paid API, no network access and no extra dependency. An implementation would be
 * registered as an {@link ExplanationProvider} and selected through configuration; the preservation
 * check must still run before any generated text is shown.
 */
public interface LlmExplanationProvider extends ExplanationProvider {
}
