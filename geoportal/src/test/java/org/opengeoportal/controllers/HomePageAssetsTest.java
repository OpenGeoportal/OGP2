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
 * ignores case, but the jar and Linux servers don't. The application's own CSS and JavaScript come
 * from the Vite bundles in dist/, which Maven builds before the tests run.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomePageAssetsTest {

    /** Classpath directories the test profile serves static files from. */
    private static final List<String> STATIC_ROOTS = List.of("static/", "local_resources/");

    private static final Pattern LOCAL_ASSET = Pattern.compile("(?:href|src)=\"/?((?:css|javascript|local|dist)/[^\"]+)\"");

    /** A bundle URL with the content hash the resource chain adds, e.g. dist/ogp-0123abcd.js. */
    private static final Pattern VERSIONED_BUNDLE = Pattern.compile("dist/ogp-[0-9a-f]{32}\\.(css|js)");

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
        assertTrue(assets.size() > 10, "expected the home page to link its libraries and bundles, found " + assets);

        List<String> bundles = assets.stream().filter(asset -> asset.startsWith("dist/")).toList();
        assertTrue(bundles.size() == 2 && bundles.stream().allMatch(b -> VERSIONED_BUNDLE.matcher(b).matches()),
                "expected ogp.css and ogp.js with a content hash, found " + bundles);

        for (String asset : assets) {
            mockMvc.perform(get("/" + asset)).andExpect(status().isOk());
            // the hash is only in the URL; the file itself is dist/ogp.js
            String fileName = asset.replaceFirst("^(dist/ogp)-[0-9a-f]{32}(\\.\\w+)$", "$1$2");
            assertTrue(existsWithExactName(fileName), "no file named exactly " + fileName + " (check its case)");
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
