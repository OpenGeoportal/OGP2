package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opengeoportal.search.OGPRecordV3;
import org.opengeoportal.search.StubSearchClientConfig;
import org.opengeoportal.search.StubSearchResults;
import org.opengeoportal.testsupport.FakeOgcServer;
import org.opengeoportal.testsupport.FakeOgcServer.CannedResponse;
import org.opengeoportal.testsupport.FakeOgcServer.ReceivedRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Clicking the map: /featureInfo sends a WMS GetFeatureInfo request for the layer and turns the HTML
 * table GeoServer returns into attribute rows. A fake server stands in for GeoServer.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StubSearchClientConfig.class)
class FeatureInfoTest {

    private static final String FEATURE_INFO_HTML = """
            <html><body><table class="featureInfo">
            <caption class="featureInfo">MATOWNS</caption>
            <tr><th>fid</th><th>TOWN</th><th>POP2010</th></tr>
            <tr><td>MATOWNS.1</td><td>Medford</td><td>56173</td></tr>
            <tr><td>MATOWNS.2</td><td>Somerville</td><td>75754</td></tr>
            </table></body></html>""";

    private static FakeOgcServer fakeServer;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StubSearchResults stubSearchResults;

    @BeforeAll
    static void startFakeServer() throws IOException {
        fakeServer = new FakeOgcServer();
        fakeServer.respondAt("/geoserver/wms", request ->
                request.query() != null && request.query().contains("REQUEST=GetFeatureInfo")
                        ? CannedResponse.ok("text/html;charset=UTF-8", FEATURE_INFO_HTML)
                        : new CannedResponse(400, "text/plain", "unexpected WMS request".getBytes(StandardCharsets.UTF_8)));
    }

    @AfterAll
    static void stopFakeServer() {
        fakeServer.close();
    }

    @BeforeEach
    void stubLayer() {
        stubSearchResults.clear();
        fakeServer.forgetRequests();
        OGPRecordV3 layer = new OGPRecordV3();
        layer.setLayerId("Example.MATowns");
        layer.setName("MATOWNS");
        layer.setWorkspaceName("sde");
        layer.setInstitution("Example");
        layer.setAccess("Public");
        layer.setDataType("Polygon");
        layer.setLayerDisplayName("Massachusetts Town Boundaries");
        layer.setLocation("{\"wms\": [\"" + fakeServer.baseUrl() + "/geoserver/wms\"]}");
        stubSearchResults.setRecords(List.of(layer));
    }

    @Test
    void clickedFeaturesComeBackAsAttributeRows() throws Exception {
        mockMvc.perform(get("/featureInfo")
                        .param("ogpid", "Example.MATowns")
                        .param("coord", "-71.11", "42.42")
                        .param("bbox", "-72.0", "42.0", "-70.0", "43.0")
                        .param("srs", "EPSG:4326")
                        .param("pixel", "10", "20")
                        .param("size", "256", "256"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.layerId").value("Example.MATowns"))
                .andExpect(jsonPath("$.title").value("Massachusetts Town Boundaries"))
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.features.length()").value(2))
                .andExpect(jsonPath("$.features[0].TOWN").value("Medford"))
                .andExpect(jsonPath("$.features[1].POP2010").value("75754"));

        ReceivedRequest getFeatureInfo = fakeServer.receivedRequests().get(0);
        String query = getFeatureInfo.query();
        assertTrue(query.contains("QUERY_LAYERS=sde%3AMATOWNS"), query);
        assertTrue(query.contains("X=10") && query.contains("Y=20"), query);
        assertTrue(query.contains("WIDTH=256") && query.contains("HEIGHT=256"), query);
        assertTrue(query.contains("SRS=EPSG%3A4326"), query);
    }

    @Test
    void unreachableWmsGivesAnErrorInsteadOfFailing() throws Exception {
        stubSearchResults.clear();
        OGPRecordV3 layer = new OGPRecordV3();
        layer.setLayerId("Example.Offline");
        layer.setName("OFFLINE");
        layer.setWorkspaceName("sde");
        layer.setInstitution("Example");
        layer.setAccess("Public");
        layer.setDataType("Polygon");
        layer.setLayerDisplayName("Offline layer");
        layer.setLocation("{\"wms\": [\"" + fakeServer.baseUrl() + "/no-such-service/wms\"]}");
        stubSearchResults.setRecords(List.of(layer));

        mockMvc.perform(get("/featureInfo")
                        .param("ogpid", "Example.Offline")
                        .param("coord", "-71.11", "42.42")
                        .param("bbox", "-72.0", "42.0", "-70.0", "43.0")
                        .param("srs", "EPSG:4326")
                        .param("pixel", "10", "20")
                        .param("size", "256", "256"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.layerId").value("Example.Offline"))
                .andExpect(jsonPath("$.error").exists());
    }
}
