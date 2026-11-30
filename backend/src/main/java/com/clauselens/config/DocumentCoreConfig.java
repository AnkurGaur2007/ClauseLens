package com.clauselens.config;

import com.clauselens.document.ClauseSegmenter;
import com.clauselens.nlp.SentenceSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires pure linguistic components that are also constructed directly in unit tests. */
@Configuration
public class DocumentCoreConfig {

    @Bean
    public ClauseSegmenter clauseSegmenter(SentenceSplitter sentenceSplitter) {
        return new ClauseSegmenter(sentenceSplitter);
    }
}
