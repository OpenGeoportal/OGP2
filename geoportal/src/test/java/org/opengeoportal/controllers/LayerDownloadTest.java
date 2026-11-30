package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.opengeoportal.controllers.JqueryFormPost.postedLikeJquery;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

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

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Downloads a layer the way the browser does (requestDownload, poll requestStatus, getDownload),
 * with Solr stubbed and a fake server standing in for GeoServer and file hosts, so the whole server
 * side runs: choosing the download method, the async download, packaging and retrieval.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StubSearchClientConfig.class)
class LayerDownloadTest {

    private static final String SHAPEFILE_NAME = "towns.shp";
    private static final byte[] SHAPEFILE_BYTES = "fake shapefile".getBytes(StandardCharsets.UTF_8);

    private static final String DESCRIBE_FEATURE_TYPE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <xsd:schema xmlns:xsd="http://www.w3.org/2001/XMLSchema" xmlns:gml="http://www.opengis.net/gml" \
            xmlns:sde="http://sde.example.edu" targetNamespace="http://sde.example.edu" elementFormDefault="qualified">\
            <xsd:complexType name="MATOWNSType"><xsd:complexContent><xsd:extension base="gml:AbstractFeatureType">\
            <xsd:sequence>\
            <xsd:element maxOccurs="1" minOccurs="0" name="TOWN" nillable="true" type="xsd:string"/>\
            <xsd:element maxOccurs="1" minOccurs="0" name="the_geom" nillable="true" type="gml:MultiPolygonPropertyType"/>\
            </xsd:sequence></xsd:extension></xsd:complexContent></xsd:complexType>\
            <xsd:element name="MATOWNS" substitutionGroup="gml:_Feature" type="sde:MATOWNSType"/></xsd:schema>""";

    private static FakeOgcServer fakeServer;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StubSearchResults stubSearchResults;

    @BeforeAll
    static void startFakeServer() throws IOException {
        fakeServer = new FakeOgcServer();
        fakeServer.respondAt("/data/towns.zip", request -> CannedResponse.ok("application/zip", shapefileZip()));
        fakeServer.respondAt("/geoserver/wfs", request -> {
            if ("GET".equals(request.method()) && request.query() != null
                    && request.query().contains("REQUEST=DescribeFeatureType")) {
                return CannedResponse.ok("text/xml", DESCRIBE_FEATURE_TYPE);
            }
            if ("POST".equals(request.method()) && request.body().contains("GetFeature")) {
                return CannedResponse.ok("application/zip", shapefileZip());
            }
            return new CannedResponse(400, "text/plain", "unexpected WFS request".getBytes(StandardCharsets.UTF_8));
        });
    }

    @AfterAll
    static void stopFakeServer() {
        fakeServer.close();
    }

    @BeforeEach
    void resetStubs() {
        stubSearchResults.clear();
        fakeServer.forgetRequests();
    }

    @Test
    void publicLayerWithAFileUrlIsDownloaded() throws Exception {
        stubSearchResults.setRecords(List.of(publicVectorLayer(
                "{\"fileDownload\": \"" + fakeServer.baseUrl() + "/data/towns.zip\"}")));

        byte[] download = downloadTownsLayer();

        assertTrue(containsFile(download, SHAPEFILE_NAME), "download should contain " + SHAPEFILE_NAME);
        assertTrue(fakeServer.receivedRequests().stream().anyMatch(r -> r.path().equals("/data/towns.zip")));
    }

    @Test
    void publicLayerWithAWfsUrlIsDownloadedWithGetFeature() throws Exception {
        stubSearchResults.setRecords(List.of(publicVectorLayer(
                "{\"wfs\": \"" + fakeServer.baseUrl() + "/geoserver/wfs\"}")));

        byte[] download = downloadTownsLayer();

        assertTrue(containsFile(download, SHAPEFILE_NAME), "download should contain " + SHAPEFILE_NAME);
        ReceivedRequest getFeature = fakeServer.receivedRequests().stream()
                .filter(r -> r.method().equals("POST") && r.body().contains("GetFeature"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no GetFeature request reached the WFS server"));
        assertTrue(getFeature.body().contains("sde:MATOWNS"), getFeature.body());
        assertTrue(getFeature.body().contains("shape-zip"), getFeature.body());
    }

    /** Runs the browser's download flow for the Example.MATowns layer and returns the zip it gets. */
    private byte[] downloadTownsLayer() throws Exception {
        String requestJson = "{\"requestId\":\"\",\"layers\":[{\"layerId\":\"Example.MATowns\",\"format\":\"shp\"}],"
                + "\"bbox\":\"-73.5,41.2,-69.9,42.9\",\"email\":\"\",\"status\":\"REQUESTING\","
                + "\"requestUrl\":\"requestDownload\",\"retrieveUrl\":\"getDownload\"}";
        String requestResponse = mockMvc.perform(postedLikeJquery("/requestDownload", requestJson))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String requestId = new ObjectMapper().readTree(requestResponse).get("requestId").asString();

        String finalStatus = waitForDownload(requestId);
        assertEquals("COMPLETE_SUCCEEDED", finalStatus,
                "download finished with " + finalStatus + "; fake server saw " + fakeServer.receivedRequests());

        return mockMvc.perform(get("/getDownload").param("requestId", requestId))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    /** Polls requestStatus like the browser until the request is complete; returns its status. */
    private String waitForDownload(String requestId) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000;
        String lastStatus = null;
        while (System.currentTimeMillis() < deadline) {
            String statusJson = mockMvc.perform(get("/requestStatus").param("requestIds", requestId))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode request = new ObjectMapper().readTree(statusJson).path("requestStatus").path(0);
            lastStatus = request.path("status").asString();
            if (lastStatus.startsWith("COMPLETE")) {
                return lastStatus;
            }
            Thread.sleep(200);
        }
        fail("download " + requestId + " didn't complete in 30 s; last status " + lastStatus);
        return lastStatus;
    }

    private static OGPRecordV3 publicVectorLayer(String location) {
        OGPRecordV3 layer = new OGPRecordV3();
        layer.setLayerId("Example.MATowns");
        layer.setName("MATOWNS");
        layer.setWorkspaceName("sde");
        layer.setInstitution("Example");
        layer.setAccess("Public");
        layer.setDataType("Polygon");
        layer.setLayerDisplayName("Massachusetts Town Boundaries");
        layer.setLocation(location);
        layer.setMinX(-73.5);
        layer.setMaxX(-69.9);
        layer.setMinY(41.2);
        layer.setMaxY(42.9);
        return layer;
    }

    private static byte[] shapefileZip() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
                zip.putNextEntry(new ZipEntry(SHAPEFILE_NAME));
                zip.write(SHAPEFILE_BYTES);
                zip.closeEntry();
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether the zip, or a zip inside it, has an entry with this file name. */
    private static boolean containsFile(byte[] zipBytes, String fileName) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.equals(fileName) || name.endsWith("/" + fileName)) {
                    return true;
                }
                if (name.endsWith(".zip") && containsFile(zip.readAllBytes(), fileName)) {
                    return true;
                }
            }
        }
        return false;
    }
}
