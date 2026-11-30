package com.clauselens.nlp;

import opennlp.tools.postag.POSModel;
import opennlp.tools.sentdetect.SentenceModel;
import opennlp.tools.tokenize.TokenizerModel;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Loads the three official English OpenNLP models once. The model binaries are not committed
 * because the official download endpoint was unavailable in this environment; when they are placed
 * under {@code src/main/resources/models}, selecting {@code clauselens.nlp.backend=opennlp} uses them.
 */
public final class OpenNlpModels {

    private static OpenNlpModels instance;

    private final SentenceModel sentenceModel;
    private final TokenizerModel tokenizerModel;
    private final POSModel posModel;

    private OpenNlpModels(SentenceModel sentenceModel, TokenizerModel tokenizerModel, POSModel posModel) {
        this.sentenceModel = sentenceModel;
        this.tokenizerModel = tokenizerModel;
        this.posModel = posModel;
    }

    public static synchronized OpenNlpModels shared() {
        if (instance == null) {
            instance = new OpenNlpModels(
                    read("models/en-sent.bin", SentenceModel::new),
                    read("models/en-token.bin", TokenizerModel::new),
                    read("models/en-pos-maxent.bin", POSModel::new));
        }
        return instance;
    }

    private static <T> T read(String path, ModelReader<T> reader) {
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new IllegalStateException("OpenNLP backend selected but " + path
                    + " is missing. Download the official English models into src/main/resources/models,"
                    + " or set clauselens.nlp.backend=heuristic.");
        }
        try (InputStream input = resource.getInputStream()) {
            return reader.read(input);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load the OpenNLP model " + path + ".", ex);
        }
    }

    public SentenceModel sentenceModel() {
        return sentenceModel;
    }

    public TokenizerModel tokenizerModel() {
        return tokenizerModel;
    }

    public POSModel posModel() {
        return posModel;
    }

    @FunctionalInterface
    private interface ModelReader<T> {
        T read(InputStream input) throws IOException;
    }
}
