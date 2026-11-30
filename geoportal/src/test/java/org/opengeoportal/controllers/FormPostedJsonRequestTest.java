package org.opengeoportal.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.opengeoportal.download.DownloadHandler;
import org.opengeoportal.download.DownloadHandlerFactory;
import org.opengeoportal.download.DownloadRequest;
import org.opengeoportal.proxy.ImageHandler;
import org.opengeoportal.proxy.ImageHandlerFactory;
import org.opengeoportal.proxy.ImageRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The frontend posts download and image requests as raw JSON with jQuery's default content type,
 * application/x-www-form-urlencoded. The JSON then arrives as a form field name with no value, and
 * the body Spring passes on ends with "=". These tests send the requests the same way, with the CSRF
 * token in a header as main.js does. MockMvc doesn't parse a form body into parameters the way Tomcat
 * does, so {@link #postedLikeJquery} adds the parameter Tomcat would: the JSON as a name, no value.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FormPostedJsonRequestTest {

    private static final UUID REQUEST_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DownloadHandlerFactory downloadHandlerFactory;

    @MockitoBean
    ImageHandlerFactory imageHandlerFactory;

    @Test
    void downloadRequestPostedAsFormIsParsed() throws Exception {
        DownloadHandler downloadHandler = mock(DownloadHandler.class);
        when(downloadHandlerFactory.getObject()).thenReturn(downloadHandler);
        when(downloadHandler.requestLayers(any())).thenReturn(REQUEST_ID);

        // as built by downloadQueue.js getRequestParams for a layer download
        String body = "{\"requestId\":\"\",\"layers\":["
                + "{\"layerId\":\"Tufts.MATowns\",\"format\":\"shapefile\"},"
                + "{\"layerId\":\"Harvard.Roads\",\"format\":\"kmz\"}],"
                + "\"bbox\":\"-73.5,41.2,-69.9,42.9\",\"email\":\"\",\"status\":\"REQUESTING\","
                + "\"requestUrl\":\"requestDownload\",\"retrieveUrl\":\"getDownload\"}";

        mockMvc.perform(postedLikeJquery("/requestDownload", body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(REQUEST_ID.toString()));

        ArgumentCaptor<DownloadRequest> parsed = ArgumentCaptor.forClass(DownloadRequest.class);
        verify(downloadHandler).requestLayers(parsed.capture());
        assertEquals(Set.of("Tufts.MATowns", "Harvard.Roads"), parsed.getValue().getRequestedLayerIds());
        assertEquals("kmz", parsed.getValue().getRequestedFormatForLayerId("Harvard.Roads"));
        assertEquals(42.9, parsed.getValue().getBounds().getMaxY());
    }

    @Test
    void imageRequestPostedAsFormIsParsed() throws Exception {
        ImageHandler imageHandler = mock(ImageHandler.class);
        when(imageHandlerFactory.getObject()).thenReturn(imageHandler);
        when(imageHandler.requestImage(anyString(), any())).thenReturn(REQUEST_ID);

        // as built by downloadQueue.js for an image export
        String body = "{\"format\":\"image/png\",\"width\":800,\"height\":600,"
                + "\"bbox\":\"-73.5,41.2,-69.9,42.9\",\"srs\":\"EPSG:3857\","
                + "\"layers\":[{\"layerId\":\"Tufts.MATowns\",\"opacity\":80,\"zIndex\":1}]}";

        mockMvc.perform(postedLikeJquery("/requestImage", body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(REQUEST_ID.toString()));

        ArgumentCaptor<ImageRequest> parsed = ArgumentCaptor.forClass(ImageRequest.class);
        verify(imageHandler).requestImage(anyString(), parsed.capture());
        assertEquals(Set.of("Tufts.MATowns"), parsed.getValue().getLayerIds());
        assertEquals("image/png", parsed.getValue().getFormat());
        assertEquals(800, parsed.getValue().getWidth());
        assertEquals("EPSG:3857", parsed.getValue().getSrs());
    }

    /** A POST of raw JSON with jQuery's default form content type, as Tomcat presents it. */
    private static MockHttpServletRequestBuilder postedLikeJquery(String url, String json) {
        return post(url).with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content(json)
                .param(json, "");
    }
}
