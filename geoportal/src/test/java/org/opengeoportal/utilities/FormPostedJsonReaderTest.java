package org.opengeoportal.utilities;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FormPostedJsonReaderTest {

    private static final String JSON = "{\"bbox\":\"-73.5,41.2,-69.9,42.9\",\"email\":\"a+b@example.edu\"}";

    @Test
    void readsJsonRebuiltFromAFormFieldName() {
        // what Spring passes to @RequestBody String for a form POST whose body is the JSON
        String formBody = URLEncoder.encode(JSON, StandardCharsets.UTF_8) + "=";

        Map<?, ?> parsed = FormPostedJsonReader.readFormPostedJson(formBody, Map.class);

        assertEquals("-73.5,41.2,-69.9,42.9", parsed.get("bbox"));
        assertEquals("a+b@example.edu", parsed.get("email"));
    }

    @Test
    void readsUrlEncodedJsonWithoutTheTrailingEquals() {
        Map<?, ?> parsed = FormPostedJsonReader.readFormPostedJson(
                URLEncoder.encode(JSON, StandardCharsets.UTF_8), Map.class);

        assertEquals("a+b@example.edu", parsed.get("email"));
    }
}
