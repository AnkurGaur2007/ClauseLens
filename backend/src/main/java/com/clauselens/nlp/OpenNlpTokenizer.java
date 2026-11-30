package com.clauselens.nlp;

import opennlp.tools.tokenize.TokenizerME;

import java.util.Arrays;
import java.util.List;

public class OpenNlpTokenizer implements Tokenizer {

    private final TokenizerME tokenizer;

    public OpenNlpTokenizer(OpenNlpModels models) {
        this.tokenizer = new TokenizerME(models.tokenizerModel());
    }

    @Override
    public synchronized List<String> tokenize(String text) {
        if (text == null) {
            return List.of();
        }
        return Arrays.stream(tokenizer.tokenize(text)).toList();
    }

    @Override
    public String backend() {
        return "opennlp";
    }
}
