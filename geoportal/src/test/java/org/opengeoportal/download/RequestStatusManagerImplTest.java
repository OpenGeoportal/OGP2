package org.opengeoportal.download;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.opengeoportal.proxy.ImageRequest;

class RequestStatusManagerImplTest {

	@Test
	void requestsFollowTheSessionToItsNewIdAndAreRemovedWithIt() {
		RequestStatusManagerImpl manager = new RequestStatusManagerImpl();
		DownloadRequest download = new DownloadRequest();
		UUID downloadId = UUID.randomUUID();
		download.setRequestId(downloadId);
		download.setSessionId("before-login");
		manager.addDownloadRequest(download);
		UUID imageId = UUID.randomUUID();
		manager.addImageRequest(imageId, "before-login", new ImageRequest());

		manager.moveRequestsToSession("before-login", "after-login");
		manager.removeRequestsBySessionId("before-login");
		assertThat(manager.getDownloadRequest(downloadId)).isNotNull();
		assertThat(manager.getImageRequest(imageId)).isNotNull();

		manager.removeRequestsBySessionId("after-login");
		assertThat(manager.getDownloadRequest(downloadId)).isNull();
		assertThat(manager.getImageRequest(imageId)).isNull();
	}
}
