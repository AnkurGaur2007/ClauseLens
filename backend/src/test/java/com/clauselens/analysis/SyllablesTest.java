package com.clauselens.analysis;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SyllablesTest {

    @Test
    void countsKnownWordsAndRecordsMeasuredAccuracy() {
        Map<String, Integer> expected = new LinkedHashMap<>();
        expected.put("the", 1);
        expected.put("cat", 1);
        expected.put("sat", 1);
        expected.put("mat", 1);
        expected.put("dog", 1);
        expected.put("run", 1);
        expected.put("walk", 1);
        expected.put("walked", 1);
        expected.put("wanted", 2);
        expected.put("created", 3);
        expected.put("table", 2);
        expected.put("people", 2);
        expected.put("little", 2);
        expected.put("apple", 2);
        expected.put("simple", 2);
        expected.put("candle", 2);
        expected.put("bottle", 2);
        expected.put("purple", 2);
        expected.put("turtle", 2);
        expected.put("gentle", 2);
        expected.put("make", 1);
        expected.put("take", 1);
        expected.put("time", 1);
        expected.put("home", 1);
        expected.put("life", 1);
        expected.put("fire", 1);
        expected.put("hour", 1);
        expected.put("our", 1);
        expected.put("queue", 1);
        expected.put("science", 2);
        expected.put("quiet", 2);
        expected.put("being", 2);
        expected.put("doing", 2);
        expected.put("every", 2);
        expected.put("business", 2);
        expected.put("beautiful", 3);
        expected.put("family", 3);
        expected.put("camera", 3);
        expected.put("chocolate", 3);
        expected.put("orange", 2);
        expected.put("idea", 3);
        expected.put("area", 3);
        expected.put("museum", 3);
        expected.put("vegetable", 4);
        expected.put("comfortable", 4);
        expected.put("temperature", 4);
        expected.put("literature", 4);
        expected.put("necessary", 4);
        expected.put("ordinary", 4);
        expected.put("dictionary", 4);
        expected.put("library", 3);
        expected.put("nation", 2);
        expected.put("station", 2);
        expected.put("vision", 2);
        expected.put("question", 2);
        expected.put("rhythm", 2);
        expected.put("poem", 2);
        expected.put("poet", 2);
        expected.put("real", 2);
        expected.put("really", 3);
        expected.put("cereal", 3);
        expected.put("theatre", 2);
        expected.put("centre", 2);
        expected.put("lawyer", 2);
        expected.put("payment", 2);
        expected.put("agreement", 3);
        expected.put("termination", 4);
        expected.put("indemnification", 6);
        expected.put("notwithstanding", 4);
        expected.put("jurisdiction", 4);
        expected.put("arbitration", 4);
        expected.put("negligence", 3);
        expected.put("warranty", 3);
        expected.put("insurance", 3);
        expected.put("coverage", 3);
        expected.put("premium", 3);
        expected.put("landlord", 2);
        expected.put("premises", 3);
        expected.put("property", 3);
        expected.put("damage", 2);
        expected.put("repair", 2);
        expected.put("deposit", 3);
        expected.put("signature", 3);
        expected.put("witness", 2);
        expected.put("clause", 1);
        expected.put("lease", 1);
        expected.put("tenant", 2);
        expected.put("rent", 1);
        expected.put("notice", 2);
        expected.put("default", 2);
        expected.put("remedy", 3);
        expected.put("obligation", 4);
        expected.put("provision", 3);
        expected.put("condition", 3);
        expected.put("transfer", 2);
        expected.put("assign", 2);
        expected.put("assignment", 3);
        expected.put("indemnify", 4);
        expected.put("breach", 1);
        expected.put("waiver", 2);
        expected.put("force", 1);
        expected.put("majeure", 2);
        expected.put("residential", 4);
        expected.put("terminate", 3);
        expected.put("governed", 2);
        expected.put("reasonable", 4);
        expected.put("customer", 3);
        expected.put("supplier", 3);
        expected.put("service", 2);
        expected.put("licence", 2);
        expected.put("software", 2);
        expected.put("privacy", 3);
        expected.put("personal", 3);
        expected.put("data", 2);
        expected.put("processing", 3);
        expected.put("technical", 3);
        expected.put("consequential", 4);
        expected.put("profit", 2);
        expected.put("written", 2);
        expected.put("material", 4);
        expected.put("exclusive", 3);
        expected.put("entire", 2);
        expected.put("supersede", 3);
        expected.put("discussions", 3);
        expected.put("effective", 3);
        expected.put("tenancy", 3);

        int mismatches = 0;
        for (Map.Entry<String, Integer> entry : expected.entrySet()) {
            int actual = Syllables.count(entry.getKey());
            if (actual != entry.getValue()) {
                mismatches++;
                System.out.println("SYLLABLE MISMATCH: " + entry.getKey() + " expected "
                        + entry.getValue() + " but was " + actual);
            }
        }
        double accuracy = 1.0 - ((double) mismatches / expected.size());
        System.out.printf("MEASURED SYLLABLE ACCURACY: %.2f%% (%d words, %d mismatches)%n",
                accuracy * 100, expected.size(), mismatches);

        assertThat(expected.size()).isGreaterThanOrEqualTo(60);
        assertThat(accuracy).isGreaterThanOrEqualTo(0.90);
    }
}
