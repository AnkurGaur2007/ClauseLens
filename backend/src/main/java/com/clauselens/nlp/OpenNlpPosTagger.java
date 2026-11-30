package com.clauselens.nlp;

import opennlp.tools.postag.POSTaggerME;

import java.util.ArrayList;
import java.util.List;

public class OpenNlpPosTagger implements PosTagger {

    private final POSTaggerME tagger;

    public OpenNlpPosTagger(OpenNlpModels models) {
        this.tagger = new POSTaggerME(models.posModel());
    }

    @Override
    public synchronized List<TaggedToken> tag(List<String> tokens) {
        String[] input = tokens.toArray(String[]::new);
        String[] tags = tagger.tag(input);
        List<TaggedToken> result = new ArrayList<>(input.length);
        for (int i = 0; i < input.length; i++) {
            result.add(new TaggedToken(input[i], tags[i]));
        }
        return result;
    }

    @Override
    public String backend() {
        return "opennlp";
    }
}
