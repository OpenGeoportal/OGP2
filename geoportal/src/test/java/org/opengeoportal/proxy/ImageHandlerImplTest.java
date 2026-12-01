package org.opengeoportal.proxy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImageHandlerImplTest {

	@Test
	void browserSuppliedValuesCantAddParametersToTheGetMapRequest() {
		String query = ImageHandlerImpl.buildBaseQuery("image/png",
				"-180,-90,180,90&LAYERS=ws:restricted", "EPSG:3857", 400, 600);

		assertThat(query).doesNotContain("&LAYERS=");
		assertThat(query).contains("BBOX=-180%2C-90%2C180%2C90%26LAYERS%3Dws%3Arestricted");
	}

	@Test
	void buildsTheUsualPngQuery() {
		assertThat(ImageHandlerImpl.buildBaseQuery("image/png", "-71.2,42.3,-71.0,42.4", "EPSG:4326", 400, 600))
				.isEqualTo("SERVICE=WMS&version=1.1.1&REQUEST=GetMap&FORMAT=image%2Fpng&SRS=EPSG%3A4326"
						+ "&STYLES=&BBOX=-71.2%2C42.3%2C-71.0%2C42.4&TILED=false&TRANSPARENT=true&HEIGHT=400&WIDTH=600");
	}
}
