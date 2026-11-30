package com.clauselens.nlp;

import opennlp.tools.sentdetect.SentenceDetectorME;

import java.util.Arrays;
import java.util.List;

/** OpenNLP-backed splitter. The detector is not thread-safe, so access is synchronised. */
public class OpenNlpSentenceSplitter implements SentenceSplitter {

    private final SentenceDetectorME detector;

    public OpenNlpSentenceSplitter(OpenNlpModels models) {
        this.detector = new SentenceDetectorME(models.sentenceModel());
    }

    @Override
    public synchronized List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(detector.sentDetect(text)).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    @Override
    public String backend() {
        return "opennlp";
    }
}
