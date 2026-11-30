package org.opengeoportal.utilities;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads JSON that the frontend posts as the body of an {@code application/x-www-form-urlencoded}
 * request (jQuery's default). The servlet container parses that body as a form with the JSON as a
 * field name and no value, so the body Spring hands to {@code @RequestBody String} is the URL-encoded
 * JSON followed by "=". Jackson 2 ignored anything after the JSON; Jackson 3 rejects it by default.
 */
public final class FormPostedJsonReader {

    private static final JsonMapper LENIENT_MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private FormPostedJsonReader() {
    }

    public static <T> T readFormPostedJson(String formBody, Class<T> valueType) {
        return LENIENT_MAPPER.readValue(URLDecoder.decode(formBody, StandardCharsets.UTF_8), valueType);
    }
}
