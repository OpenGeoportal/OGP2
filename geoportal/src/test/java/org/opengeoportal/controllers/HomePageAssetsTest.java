package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Every local stylesheet and script the home page links to must be served, so a moved or renamed
 * file shows up as a test failure instead of a broken page. File names must match exactly: macOS
 * ignores case, but the jar and Linux servers don't.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomePageAssetsTest {

    /** Classpath directories the test profile serves static files from. */
    private static final List<String> STATIC_ROOTS = List.of("static/", "local_resources/");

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
            assertTrue(existsWithExactName(asset), "no file named exactly " + asset + " (check its case)");
        }
    }

    private static boolean existsWithExactName(String asset) throws IOException {
        int slash = asset.lastIndexOf('/');
        String directory = asset.substring(0, slash);
        String fileName = asset.substring(slash + 1);
        for (String root : STATIC_ROOTS) {
            ClassPathResource dir = new ClassPathResource(root + directory);
            if (dir.exists() && Arrays.asList(dir.getFile().list()).contains(fileName)) {
                return true;
            }
        }
        return false;
    }
}
