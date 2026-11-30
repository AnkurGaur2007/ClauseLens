package com.clauselens.nlp;

import java.util.List;

public interface Tokenizer {

    List<String> tokenize(String text);

    String backend();
}
