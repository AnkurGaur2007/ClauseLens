package com.clauselens.nlp;

import java.util.List;

/** Splits text into sentences. Implementations must be deterministic and thread-safe. */
public interface SentenceSplitter {

    List<String> split(String text);

    /** Backend identifier recorded with derived features (for example "heuristic" or "opennlp"). */
    String backend();
}
