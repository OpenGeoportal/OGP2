package org.opengeoportal.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opengeoportal.download.DownloadRequest;
import org.opengeoportal.download.RequestStatusManager;
import org.opengeoportal.download.types.LayerRequest;
import org.opengeoportal.download.types.MethodLevelDownloadRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class DownloadRetrievalControllerTest {

	@Test
	void waitsForAPackageThatIsSetAfterTheRequestArrives(@TempDir Path tmp) throws Exception {
		File zip = Files.writeString(tmp.resolve("layers.zip"), "zip bytes").toFile();

		LayerRequest layer = mock(LayerRequest.class);
		when(layer.getShouldHaveFiles()).thenReturn(true);
		MethodLevelDownloadRequest methodRequest = mock(MethodLevelDownloadRequest.class);
		when(methodRequest.getRequestList()).thenReturn(List.of(layer));

		// not packaged yet on the first two looks, then ready
		DownloadRequest downloadRequest = mock(DownloadRequest.class);
		when(downloadRequest.getRequestList()).thenReturn(List.of(methodRequest));
		when(downloadRequest.getDownloadPackage()).thenReturn(null, null, zip);

		UUID requestId = UUID.randomUUID();
		RequestStatusManager statusManager = mock(RequestStatusManager.class);
		when(statusManager.getDownloadRequest(requestId)).thenReturn(downloadRequest);

		MockHttpServletResponse response = new MockHttpServletResponse();
		new DownloadRetrievalController(statusManager).getDownload(requestId.toString(), response);

		assertThat(response.getContentType()).isEqualTo("application/zip");
		assertThat(response.getHeader("Content-Disposition")).contains("layers.zip");
		assertThat(response.getContentAsString()).isEqualTo("zip bytes");
	}
}
