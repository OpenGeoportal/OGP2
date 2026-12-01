package org.opengeoportal.metadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opengeoportal.search.MetadataRecord;
import org.opengeoportal.search.exception.LayerNotFoundException;
import org.opengeoportal.service.SearchService;

class MetadataFromSolrTest {

	private static MetadataRecord recordWithFgdc(String fgdcText) {
		MetadataRecord record = new MetadataRecord();
		record.setFgdcText(fgdcText);
		return record;
	}

	@Test
	void downloadMetadataIsLookedUpByLayerIdNotByName(@TempDir Path tmp) throws Exception {
		SearchService search = mock(SearchService.class);
		when(search.findMetadataRecordById("Tufts.Roads")).thenReturn(recordWithFgdc("<metadata><title>Tufts roads</title></metadata>"));
		MetadataFromSolr metadata = new MetadataFromSolr(search, new CachingTransformerProvider(), new XmlParserFactory());

		File written = metadata.getXMLFile("Tufts.Roads", tmp.resolve("roads.shp.xml").toFile());

		assertThat(Files.readString(written.toPath())).contains("Tufts roads");
		verify(search, never()).findMetadataRecordByName(any());
	}

	@Test
	void aLayerWithoutMetadataGetsNoFileRatherThanNull(@TempDir Path tmp) throws Exception {
		SearchService search = mock(SearchService.class);
		when(search.findMetadataRecordById("Tufts.Empty")).thenReturn(recordWithFgdc(""));
		MetadataFromSolr metadata = new MetadataFromSolr(search, new CachingTransformerProvider(), new XmlParserFactory());
		File target = tmp.resolve("empty.xml").toFile();

		assertThatThrownBy(() -> metadata.getXMLFile("Tufts.Empty", target)).isInstanceOf(LayerNotFoundException.class);
		assertThat(target).doesNotExist();
	}
}
