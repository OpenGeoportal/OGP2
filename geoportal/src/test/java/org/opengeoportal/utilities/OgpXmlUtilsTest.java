package org.opengeoportal.utilities;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;

class OgpXmlUtilsTest {

	private static Document parseXml(String xml) throws Exception {
		return OgpXmlUtils.getDocument(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void externalEntitiesAreNotRead(@TempDir Path tmp) throws Exception {
		Path secret = Files.writeString(tmp.resolve("secret.txt"), "top-secret-contents");
		String xml = "<?xml version=\"1.0\"?>\n"
				+ "<!DOCTYPE metadata [<!ENTITY leak SYSTEM \"" + secret.toUri() + "\">]>\n"
				+ "<metadata><title>&leak;</title></metadata>";

		Document document;
		try {
			document = parseXml(xml);
		} catch (Exception refused) {
			return; // refusing the document is fine too
		}
		assertThat(document.getDocumentElement().getTextContent()).doesNotContain("top-secret-contents");
	}

	@Test
	void fgdcRecordWithAnExternalDtdStillParses() throws Exception {
		String xml = "<?xml version=\"1.0\"?>\n"
				+ "<!DOCTYPE metadata SYSTEM \"http://www.fgdc.gov/metadata/fgdc-std-001-1998.dtd\">\n"
				+ "<metadata><idinfo><citation>Roads</citation></idinfo></metadata>";

		assertThat(parseXml(xml).getDocumentElement().getTextContent()).isEqualTo("Roads");
	}
}
