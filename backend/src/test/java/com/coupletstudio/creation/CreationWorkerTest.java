package com.coupletstudio.creation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreationWorkerTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void readsSingularCandidateKeyReturnedByDeepSeek() throws Exception {
        var reply = JSON.readTree("{\"couplet\":[{\"lowerLine\":\"暮雨洗青山\"}]}");
        assertEquals("暮雨洗青山", CreationWorker.coupletRows(reply).get(0).path("lowerLine").asText());
    }

    @Test
    void prefersTheRequestedPluralCandidateKey() throws Exception {
        var reply = JSON.readTree("{\"couplets\":[{\"lowerLine\":\"暮雨洗青山\"}],\"couplet\":[]}");
        assertEquals(reply.path("couplets"), CreationWorker.coupletRows(reply));
    }
}
