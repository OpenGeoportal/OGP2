package org.opengeoportal.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opengeoportal.security.LayerPermissionEvaluator;
import org.opengeoportal.service.SearchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;

/**
 * Checks that {@code @PostFilter("hasPermission(...)")} on
 * {@link SearchService#findAllowedRecordsById} goes through {@link LayerPermissionEvaluator}: public
 * layers are always allowed, and restricted layers only for a logged-in user of the login repository
 * ({@code tufts} in the test profile).
 */
@SpringBootTest
@ActiveProfiles("test")
class LayerPermissionFilterTest {

    @TestConfiguration
    static class MockSearchClientConfig {
        @Bean
        @Primary
        SearchClient mockSearchClient() {
            return mock(SearchClient.class);
        }
    }

    @Autowired
    SearchClient searchClient;

    @Autowired
    SearchService searchService;

    @BeforeEach
    void stubSearchResults() throws Exception {
        // Mutable, like the Solr results: @PostFilter removes entries in place.
        List<OGPRecord> docs = new ArrayList<>(List.of(
                layerRecord("Harvard.Public", "Harvard", "Public"),
                layerRecord("Tufts.Restricted", "Tufts", "Restricted"),
                layerRecord("Harvard.Restricted", "Harvard", "Restricted")));
        when(searchClient.ogpRecordSearch(any())).thenReturn(new PortalSearchResponse(docs, 0, docs.size(), docs.size()));
    }

    @Test
    @WithAnonymousUser
    void anonymousUserGetsOnlyPublicLayers() throws Exception {
        assertEquals(List.of("Harvard.Public"), allowedLayerIds());
    }

    @Test
    @WithMockUser(roles = "USER")
    void loggedInUserAlsoGetsRestrictedLayersFromTheLoginRepository() throws Exception {
        assertEquals(List.of("Harvard.Public", "Tufts.Restricted"), allowedLayerIds());
    }

    @Test
    @WithMockUser(roles = "OTHER")
    void userWithoutRoleUserGetsOnlyPublicLayers() throws Exception {
        assertEquals(List.of("Harvard.Public"), allowedLayerIds());
    }

    @Test
    @WithAnonymousUser
    void unfilteredLookupReturnsEverything() throws Exception {
        List<String> ids = searchService.findRecordsById(List.of("any")).stream()
                .map(OGPRecord::getLayerId).collect(Collectors.toList());
        assertEquals(List.of("Harvard.Public", "Tufts.Restricted", "Harvard.Restricted"), ids);
    }

    private List<String> allowedLayerIds() throws Exception {
        return searchService.findAllowedRecordsById(List.of("any")).stream()
                .map(OGPRecord::getLayerId).collect(Collectors.toList());
    }

    private static OGPRecord layerRecord(String layerId, String institution, String access) {
        OGPRecordV3 layer = new OGPRecordV3();
        layer.setLayerId(layerId);
        layer.setInstitution(institution);
        layer.setAccess(access);
        return layer;
    }
}
