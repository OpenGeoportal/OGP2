package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opengeoportal.testsupport.FakeOgcServer;
import org.opengeoportal.testsupport.FakeOgcServer.CannedResponse;
import org.opengeoportal.testsupport.FakeOgcServer.ReceivedRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Restricted layers' map tiles go through /restricted/{repository}/wms, which forwards the request
 * to the internal GeoServer with the configured credentials. Only logged-in users of the login
 * repository (tufts in the test profile) may use it. A fake server stands in for GeoServer and, like
 * GeoServer, challenges requests without credentials.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RestrictedWmsProxyTest {

    private static final byte[] MAP_IMAGE = "fake PNG bytes".getBytes(StandardCharsets.UTF_8);
    private static final String EXPECTED_AUTHORIZATION = "Basic "
            + Base64.getEncoder().encodeToString("proxyuser:proxysecret".getBytes(StandardCharsets.UTF_8));

    private static final FakeOgcServer fakeServer = startFakeServer();

    @Autowired
    MockMvc mockMvc;

    private static FakeOgcServer startFakeServer() {
        try {
            FakeOgcServer server = new FakeOgcServer();
            server.respondAt("/geoserver/wms", request ->
                    EXPECTED_AUTHORIZATION.equals(request.header("Authorization"))
                            ? CannedResponse.ok("image/png", MAP_IMAGE)
                            : CannedResponse.basicAuthChallenge());
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The proxy appends /wms to proxy.geoserver.internal; the credentials come from the test profile. */
    @DynamicPropertySource
    static void pointProxyAtFakeGeoServer(DynamicPropertyRegistry registry) {
        registry.add("proxy.geoserver.internal", () -> fakeServer.baseUrl() + "/geoserver");
    }

    @AfterAll
    static void stopFakeServer() {
        fakeServer.close();
    }

    @BeforeEach
    void forgetRequests() {
        fakeServer.forgetRequests();
    }

    @Test
    @WithMockUser(roles = "USER")
    void loggedInUserGetsMapImageThroughTheProxyWithCredentials() throws Exception {
        byte[] image = mockMvc.perform(get("/restricted/tufts/wms")
                        .queryParam("SERVICE", "WMS")
                        .queryParam("REQUEST", "GetMap")
                        .queryParam("LAYERS", "sde:RESTRICTED")
                        .queryParam("BBOX", "-72,42,-70,43")
                        .queryParam("WIDTH", "256")
                        .queryParam("HEIGHT", "256")
                        .queryParam("FORMAT", "image/png"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertArrayEquals(MAP_IMAGE, image);
        List<ReceivedRequest> received = fakeServer.receivedRequests();
        ReceivedRequest authorized = received.get(received.size() - 1);
        assertEquals("/geoserver/wms", authorized.path());
        assertEquals(EXPECTED_AUTHORIZATION, authorized.header("Authorization"));
        assertTrue(authorized.query().contains("REQUEST=GetMap"), authorized.query());
        assertTrue(authorized.query().contains("LAYERS=sde:RESTRICTED") || authorized.query().contains("LAYERS=sde%3ARESTRICTED"),
                authorized.query());
    }

    @Test
    void anonymousUserIsForbiddenAndNothingReachesGeoServer() throws Exception {
        mockMvc.perform(get("/restricted/tufts/wms").queryParam("REQUEST", "GetMap"))
                .andExpect(status().isForbidden());

        assertTrue(fakeServer.receivedRequests().isEmpty());
    }

    @Test
    @WithMockUser(roles = "USER")
    void anotherInstitutionsRestrictedWmsIsForbidden() throws Exception {
        mockMvc.perform(get("/restricted/harvard/wms").queryParam("REQUEST", "GetMap"))
                .andExpect(status().isForbidden());

        assertTrue(fakeServer.receivedRequests().isEmpty());
    }
}
