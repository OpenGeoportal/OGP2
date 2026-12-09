package org.opengeoportal.http;

import java.io.IOException;

public interface HttpRequester {
	HttpResult sendRequest(String serviceURL,
							String requestString,
							String requestMethod,
							String contentType,
							String username,
							String password) throws IOException;

	HttpResult sendRequest(String serviceURL, String requestString,
							String requestMethod, String contentType) throws IOException;
}
