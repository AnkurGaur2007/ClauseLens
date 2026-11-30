package com.clauselens.nlp;

/** One token with a Penn-Treebank-style part-of-speech tag (VBN = past participle). */
public record TaggedToken(String token, String tag) {
}
