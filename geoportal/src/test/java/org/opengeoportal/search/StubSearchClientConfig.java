package org.opengeoportal.search;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.apache.solr.client.solrj.SolrQuery;
import org.opengeoportal.search.exception.LayerNotFoundException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the Solr client with a mock that answers from {@link StubSearchResults}. Import it with
 * {@code @Import(StubSearchClientConfig.class)}; test classes that import it share one Spring context.
 */
@TestConfiguration
public class StubSearchClientConfig {

    @Bean
    StubSearchResults stubSearchResults() {
        return new StubSearchResults();
    }

    @Bean
    @Primary
    SearchClient stubSearchClient(StubSearchResults results) throws Exception {
        SearchClient client = mock(SearchClient.class);
        when(client.ogpRecordSearch(any())).thenAnswer(invocation -> {
            List<OGPRecord> docs = results.getRecords();
            return new PortalSearchResponse(docs, 0, docs.size(), docs.size());
        });
        when(client.metadataRecordSearch(any())).thenAnswer(invocation -> {
            if (results.getMetadata() == null) {
                throw new LayerNotFoundException("No stubbed metadata");
            }
            return results.getMetadata();
        });
        when(client.termSearch(any(), any())).thenReturn(new ArrayList<>());
        // a real query object, as the real client builds, so callers can add to it
        when(client.buildSimpleParams(any(), any())).thenAnswer(invocation -> new SolrQuery(invocation.getArgument(0, String.class)));
        return client;
    }
}
