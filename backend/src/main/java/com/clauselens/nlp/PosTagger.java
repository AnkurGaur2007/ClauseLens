package com.clauselens.nlp;

import java.util.List;

public interface PosTagger {

    List<TaggedToken> tag(List<String> tokens);

    String backend();
}
