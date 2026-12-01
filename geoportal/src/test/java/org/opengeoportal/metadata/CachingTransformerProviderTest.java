package org.opengeoportal.metadata;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.xml.transform.Transformer;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.w3c.dom.Document;

/** Metadata pages are rendered by many requests at once through these shared beans. */
class CachingTransformerProviderTest {

	private static final String STYLESHEET = """
			<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
			  <xsl:output method="text"/>
			  <xsl:template match="/">title=<xsl:value-of select="/metadata/title"/></xsl:template>
			</xsl:stylesheet>
			""";

	@Test
	void concurrentParsesAndTransformsDontMixUpDocuments() throws Exception {
		CachingTransformerProvider transformers = new CachingTransformerProvider();
		XmlParserFactory parsers = new XmlParserFactory();
		ByteArrayResource stylesheet = new ByteArrayResource(STYLESHEET.getBytes(StandardCharsets.UTF_8));

		ExecutorService pool = Executors.newFixedThreadPool(8);
		try {
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < 400; i++) {
				String title = "layer-" + i;
				Callable<Boolean> render = () -> {
					Document document = parsers.getParser().parse("<metadata><title>" + title + "</title></metadata>");
					Transformer transformer = transformers.getTransformer(stylesheet, "FGDC");
					StringWriter out = new StringWriter();
					transformer.transform(new DOMSource(document), new StreamResult(out));
					return out.toString().equals("title=" + title);
				};
				results.add(pool.submit(render));
			}
			for (Future<Boolean> result : results) {
				assertThat(result.get()).isTrue();
			}
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	void identityTransformerCopiesTheDocument() throws Exception {
		Transformer identity = new CachingTransformerProvider().getIdentityTransformer("noop_to_string");
		StringWriter out = new StringWriter();
		identity.transform(new StreamSource(new StringReader("<a><b>x</b></a>")), new StreamResult(out));
		assertThat(out.toString()).contains("<b>x</b>");
	}
}
