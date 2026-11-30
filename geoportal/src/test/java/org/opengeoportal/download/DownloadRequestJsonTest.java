package org.opengeoportal.download;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;

/** The download request JSON the browser sends (downloadQueue.js getRequestParams) must parse. */
class DownloadRequestJsonTest {

    private static final String BROWSER_REQUEST = "{\"requestId\":\"\",\"layers\":["
            + "{\"layerId\":\"Tufts.MATowns\",\"format\":\"shapefile\"},"
            + "{\"layerId\":\"Harvard.Roads\",\"format\":\"kmz\"}],"
            + "\"bbox\":\"-73.5,41.2,-69.9,42.9\",\"email\":\"\",\"status\":\"REQUESTING\","
            + "\"requestUrl\":\"requestDownload\",\"retrieveUrl\":\"getDownload\"}";

    @Test
    void browserRequestParses() throws Exception {
        DownloadRequest request = new ObjectMapper().readValue(BROWSER_REQUEST, DownloadRequest.class);

        assertEquals(Set.of("Tufts.MATowns", "Harvard.Roads"), request.getRequestedLayerIds());
        assertEquals("kmz", request.getRequestedFormatForLayerId("Harvard.Roads"));
        assertEquals(-73.5, request.getBounds().getMinX());
        assertEquals(42.9, request.getBounds().getMaxY());
    }
}
