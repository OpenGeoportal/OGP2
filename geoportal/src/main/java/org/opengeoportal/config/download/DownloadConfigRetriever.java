package org.opengeoportal.config.download;

import java.io.IOException;

import tools.jackson.databind.JsonNode;

public interface DownloadConfigRetriever {

	JsonNode getDownloadConfig() throws IOException;
}
