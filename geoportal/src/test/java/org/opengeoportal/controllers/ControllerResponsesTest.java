package org.opengeoportal.controllers;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opengeoportal.search.MetadataRecord;
import org.opengeoportal.search.OGPRecordV3;
import org.opengeoportal.search.StubSearchClientConfig;
import org.opengeoportal.search.StubSearchResults;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * Pins down what the main endpoints return: Thymeleaf pages, JSON field names and formats, the
 * public proxy config, the Web Map Context XML (JAXB) and FGDC metadata (XSLT). Solr is stubbed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(StubSearchClientConfig.class)
class ControllerResponsesTest {

    private static final Map<String, String> WMC_NAMESPACES = Map.of(
            "wmc", "http://www.opengis.net/context",
            "xlink", "http://www.w3.org/1999/xlink");

    private static final String FGDC_METADATA = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            + "<metadata><idinfo><citation><citeinfo>"
            + "<origin>Tufts GIS</origin><title>Massachusetts Town Boundaries</title>"
            + "</citeinfo></citation>"
            + "<descript><abstract>Town boundaries for testing.</abstract><purpose>Tests</purpose></descript>"
            + "</idinfo><eainfo><detailed>"
            + "<attr><attrlabl>TOWN</attrlabl><attrdef>Town name</attrdef></attr>"
            + "<attr><attrlabl>POP2010</attrlabl><attrdef>Population in 2010</attrdef></attr>"
            + "</detailed></eainfo></metadata>";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StubSearchResults stubSearchResults;

    @BeforeEach
    void stubSearchResults() {
        stubSearchResults.clear();
        stubSearchResults.setRecords(List.of(townBoundaries()));

        MetadataRecord metadata = new MetadataRecord();
        metadata.setLayerId("Tufts.MATowns");
        metadata.setName("MATOWNS");
        metadata.setWorkspaceName("sde");
        metadata.setFgdcText(FGDC_METADATA);
        stubSearchResults.setMetadata(metadata);
    }

    @Test
    void homePageRendersWithTitleAndCsrfToken() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Open Geoportal</title>")))
                .andExpect(csrfMetaTagPresent());
    }

    @Test
    void userGuideRenders() throws Exception {
        mockMvc.perform(get("/userguide"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>OGP User Guide</title>")))
                .andExpect(csrfMetaTagPresent());
    }

    @Test
    void searchReturnsRecordsWithSolrFieldNames() throws Exception {
        mockMvc.perform(get("/search").param("q", "towns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numFound").value(1))
                .andExpect(jsonPath("$.docs[0].LayerId").value("Tufts.MATowns"))
                .andExpect(jsonPath("$.docs[0].Institution").value("Tufts"))
                .andExpect(jsonPath("$.docs[0].Access").value("Public"))
                .andExpect(jsonPath("$.docs[0].GeoReferenced").value(true))
                .andExpect(jsonPath("$.docs[0].Publisher[0]").value("Tufts GIS"))
                .andExpect(jsonPath("$.docs[0].MinX").value(-73.5))
                // Dates go out as epoch milliseconds (2010-01-01T00:00:00Z); the frontend relies on it.
                .andExpect(jsonPath("$.docs[0].ContentDate").value(1262304000000L));
    }

    @Test
    void searchByIdsReturnsAList() throws Exception {
        mockMvc.perform(get("/searchByIds").param("layerIds", "Tufts.MATowns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].LayerId").value("Tufts.MATowns"));
    }

    @Test
    void publicProxyConfigHidesInternalUrlAndCredentials() throws Exception {
        mockMvc.perform(get("/config/proxy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].repositoryId").value("tufts"))
                .andExpect(content().string(containsString("restricted/tufts/wms")))
                .andExpect(content().string(not(containsString("geoserver-internal.example"))))
                .andExpect(content().string(not(containsString("proxyuser"))))
                .andExpect(content().string(not(containsString("proxysecret"))));
    }

    @Test
    void webMapContextIsMarshalledWithJaxb() throws Exception {
        mockMvc.perform(get("/wmc")
                        .param("ogpids", "Tufts.MATowns")
                        .param("type", "display")
                        .param("minx", "-73.5").param("miny", "41.2")
                        .param("maxx", "-69.9").param("maxy", "42.9"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"wmc.xml\""))
                .andExpect(xpath("/wmc:ViewContext/@version", WMC_NAMESPACES).string("1.1.0"))
                .andExpect(xpath("/wmc:ViewContext/wmc:General/wmc:BoundingBox/@SRS", WMC_NAMESPACES)
                        .string("EPSG:4326"))
                .andExpect(xpath("/wmc:ViewContext/wmc:General/wmc:BoundingBox/@minx", WMC_NAMESPACES)
                        .number(-73.5))
                .andExpect(xpath("//wmc:Layer/wmc:Server/@service", WMC_NAMESPACES).string("OGC:WMS"))
                .andExpect(xpath("//wmc:Layer/wmc:Server/wmc:OnlineResource/@xlink:href", WMC_NAMESPACES)
                        .string("https://geoserver.example.edu/geoserver/wms"))
                .andExpect(xpath("//wmc:Layer/wmc:Name", WMC_NAMESPACES).string("sde:MATOWNS"))
                .andExpect(xpath("//wmc:Layer/wmc:Title", WMC_NAMESPACES).string("Massachusetts Town Boundaries"));
    }

    @Test
    void fgdcMetadataIsTransformedToHtml() throws Exception {
        mockMvc.perform(get("/catalog/Tufts.MATowns/metadata"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("Massachusetts Town Boundaries")))
                .andExpect(content().string(containsString("Town boundaries for testing.")));
    }

    @Test
    void attributeDescriptionsComeFromFgdc() throws Exception {
        mockMvc.perform(get("/catalog/Tufts.MATowns/metadata/attributeInfo"))
                .andExpect(status().isOk())
                // Attribute names come back lowercased.
                .andExpect(jsonPath("$.town").value("Town name"))
                .andExpect(jsonPath("$.pop2010").value("Population in 2010"));
    }

    private static ResultMatcher csrfMetaTagPresent() {
        return content().string(matchesPattern(
                "(?s).*<meta id=\"_csrf\" name=\"_csrf\" content=\"[^\"]+\"/>.*"));
    }

    private static OGPRecordV3 townBoundaries() {
        OGPRecordV3 layer = new OGPRecordV3();
        layer.setLayerId("Tufts.MATowns");
        layer.setName("MATOWNS");
        layer.setWorkspaceName("sde");
        layer.setInstitution("Tufts");
        layer.setAccess("Public");
        layer.setDataType("Polygon");
        layer.setLayerDisplayName("Massachusetts Town Boundaries");
        layer.setDescription("Town boundaries for testing.");
        layer.setPublisher(List.of("Tufts GIS"));
        layer.setGeoreferenced(true);
        layer.setLocation("{\"wms\": [\"https://geoserver.example.edu/geoserver/wms\"]}");
        layer.setMinX(-73.5);
        layer.setMaxX(-69.9);
        layer.setMinY(41.2);
        layer.setMaxY(42.9);
        layer.setContentDate(Date.from(Instant.parse("2010-01-01T00:00:00Z")));
        return layer;
    }
}
