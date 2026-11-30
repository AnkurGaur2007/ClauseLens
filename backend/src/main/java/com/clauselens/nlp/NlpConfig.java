package com.clauselens.nlp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Chooses OpenNLP (models required) or the deterministic heuristic backend. */
@Configuration
public class NlpConfig {

    @Bean
    public SentenceSplitter sentenceSplitter(@Value("${clauselens.nlp.backend:heuristic}") String backend) {
        return isOpenNlp(backend) ? new OpenNlpSentenceSplitter(OpenNlpModels.shared())
                : new HeuristicSentenceSplitter();
    }

    @Bean
    public Tokenizer tokenizer(@Value("${clauselens.nlp.backend:heuristic}") String backend) {
        return isOpenNlp(backend) ? new OpenNlpTokenizer(OpenNlpModels.shared()) : new RegexTokenizer();
    }

    @Bean
    public PosTagger posTagger(@Value("${clauselens.nlp.backend:heuristic}") String backend) {
        return isOpenNlp(backend) ? new OpenNlpPosTagger(OpenNlpModels.shared()) : new HeuristicPosTagger();
    }

    private static boolean isOpenNlp(String backend) {
        return "opennlp".equalsIgnoreCase(backend);
    }
}
