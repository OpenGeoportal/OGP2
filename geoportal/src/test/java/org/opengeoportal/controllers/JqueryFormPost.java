package org.opengeoportal.controllers;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Builds POSTs the way the frontend sends download and image requests: raw JSON with jQuery's
 * default content type, application/x-www-form-urlencoded, and the CSRF token in a header as main.js
 * does. Tomcat parses such a body as a form whose only field is named by the JSON and has no value;
 * MockMvc doesn't parse form bodies, so the parameter is added here to match.
 */
final class JqueryFormPost {

    private JqueryFormPost() {
    }

    static MockHttpServletRequestBuilder postedLikeJquery(String url, String json) {
        return post(url).with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content(json)
                .param(json, "");
    }
}
