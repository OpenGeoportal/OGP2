package org.opengeoportal.proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opengeoportal.proxy.ImageRequest.ImageStatus;
import org.opengeoportal.proxy.ImageRequest.LayerImage;
import org.opengeoportal.utilities.DirectoryRetriever;

class ImageCompositorImplTest {

	static {
		// as in the running app (Spring Boot sets it); otherwise AWT may try to start a GUI toolkit
		System.setProperty("java.awt.headless", "true");
	}

	private static LayerImage layerImage(String id, int zIndex) {
		LayerImage layer = new LayerImage();
		layer.setLayerId(id);
		layer.setzIndex(zIndex);
		layer.setOpacity(100);
		return layer;
	}

	@Test
	void aLayerThatWasNeverFetchedIsLeftOutOfTheImage(@TempDir Path tmp) throws Exception {
		File png = tmp.resolve("public.png").toFile();
		ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), "png", png);

		LayerImage publicLayer = layerImage("public", 1);
		publicLayer.setImageFileFuture(CompletableFuture.completedFuture(png));
		// e.g. restricted while logged out: no URL, so no image was requested
		LayerImage restrictedLayer = layerImage("restricted", 2);
		restrictedLayer.setImageStatus(ImageStatus.FAILED);

		ImageRequest request = new ImageRequest();
		request.setHeight(10);
		request.setWidth(10);
		request.setLayers(new ArrayList<>(List.of(publicLayer, restrictedLayer)));

		DirectoryRetriever directories = mock(DirectoryRetriever.class);
		when(directories.getDownloadDirectory()).thenReturn(tmp.toFile());
		ImageCompositorImpl compositor = new ImageCompositorImpl(directories);
		compositor.setMaxSizeMB(20);

		compositor.createComposite(request);

		assertThat(publicLayer.getImageStatus()).isEqualTo(ImageStatus.SUCCESS);
		assertThat(restrictedLayer.getImageStatus()).isEqualTo(ImageStatus.FAILED);
		assertThat(request.getDownloadFile()).isNotNull().exists();
	}
}
