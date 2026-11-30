package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Every local stylesheet and script the home page links to must be served, so a moved or renamed
 * file shows up as a test failure instead of a broken page.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomePageAssetsTest {

    private static final Pattern LOCAL_ASSET = Pattern.compile("(?:href|src)=\"((?:css|javascript|local)/[^\"]+)\"");

    @Autowired
    MockMvc mockMvc;

    @Test
    void everyLocalAssetOnTheHomePageIsServed() throws Exception {
        String page = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<String> assets = new ArrayList<>();
        Matcher matcher = LOCAL_ASSET.matcher(page);
        while (matcher.find()) {
            assets.add(matcher.group(1));
        }
        assertTrue(assets.size() > 60, "expected the home page to link the application assets, found " + assets);

        for (String asset : assets) {
            mockMvc.perform(get("/" + asset)).andExpect(status().isOk());
        }
    }
}
