package org.opengeoportal.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.IntStream;

import org.apache.solr.client.solrj.SolrQuery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SearchServiceImplTest {

	@Test
	void lookingUpLayersByIdAsksForEveryId() throws Exception {
		SearchClient client = mock(SearchClient.class);
		when(client.createLayerIdQueryString(anyList())).thenReturn("LayerId:(...)");
		when(client.buildSimpleParams(anyString(), anyString())).thenAnswer(call -> new SolrQuery(call.getArgument(0, String.class)));
		when(client.ogpRecordSearch(any())).thenReturn(new PortalSearchResponse(List.of(), 0, 0, 0));
		List<String> fifteenIds = IntStream.range(0, 15).mapToObj(i -> "layer" + i).toList();

		SearchServiceImpl service = new SearchServiceImpl(client);
		service.findRecordsById(fifteenIds);
		service.findAllowedRecordsById(fifteenIds);

		ArgumentCaptor<SolrQuery> queries = ArgumentCaptor.forClass(SolrQuery.class);
		verify(client, org.mockito.Mockito.times(2)).ogpRecordSearch(queries.capture());
		assertThat(queries.getAllValues()).allSatisfy(query -> assertThat(query.getRows()).isEqualTo(15));
	}
}
