package org.opengeoportal.http;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpHeaders;

/**
 * A response from {@link HttpRequester}: its status and headers travel with its body, so a requester
 * shared between threads can't hand one request's headers to another. Close it to release the
 * connection.
 */
public record HttpResult(int status, HttpHeaders headers, InputStream body) implements Closeable {

	/** The first value of the header, or "" if the response doesn't have it. */
	public String headerValue(String headerName) {
		return headers == null ? "" : headers.firstValue(headerName).orElse("");
	}

	/** The Content-Type header, or "". */
	public String contentType() {
		return headerValue("Content-Type");
	}

	@Override
	public void close() throws IOException {
		if (body != null) {
			body.close();
		}
	}
}
