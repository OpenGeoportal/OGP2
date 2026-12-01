package org.opengeoportal.download;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.opengeoportal.download.types.LayerRequest;
import org.opengeoportal.download.types.LayerRequest.Status;
import org.opengeoportal.download.types.MethodLevelDownloadRequest;

class DownloadRequestTest {

	private static MethodLevelDownloadRequest finishedMethod() {
		LayerRequest layer = mock(LayerRequest.class);
		when(layer.getShouldHaveFiles()).thenReturn(true);
		when(layer.getStatus()).thenReturn(Status.SUCCESS);
		MethodLevelDownloadRequest method = mock(MethodLevelDownloadRequest.class);
		when(method.getRequestList()).thenReturn(List.of(layer));
		return method;
	}

	@Test
	void onlyOneOfTwoFinishingDownloadMethodsGetsToPackage() throws Exception {
		DownloadRequest request = new DownloadRequest();
		// e.g. a WFS layer and a WCS layer whose downloads finish at the same moment
		request.setRequestList(new ArrayList<>(List.of(finishedMethod(), finishedMethod())));

		ExecutorService pool = Executors.newFixedThreadPool(8);
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<Boolean>> claims = new ArrayList<>();
			for (int i = 0; i < 8; i++) {
				claims.add(pool.submit(() -> {
					start.await();
					return request.claimPackaging();
				}));
			}
			start.countDown();
			int winners = 0;
			for (Future<Boolean> claim : claims) {
				if (claim.get()) {
					winners++;
				}
			}
			assertThat(winners).isEqualTo(1);
		} finally {
			pool.shutdownNow();
		}
	}
}
