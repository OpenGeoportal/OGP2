package org.opengeoportal.proxy;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.io.IOUtils;
import org.opengeoportal.http.HttpRequester;
import org.opengeoportal.http.HttpResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope("prototype")
public class GenericProxyImpl implements GenericProxy {
	final Logger logger = LoggerFactory.getLogger(this.getClass());
	
	protected final HttpRequester httpRequester;

	@Autowired
	public GenericProxyImpl(HttpRequester httpRequester) {
		this.httpRequester = httpRequester;
	}


	@Override
	public void proxyRequest(HttpServletRequest request,
			HttpServletResponse response, String remoteUrl){
		proxyRequest(request, response, remoteUrl, "", "");
	}

	@Override
	public void proxyRequest(HttpServletRequest request,
							 HttpServletResponse response, String remoteUrl, String username, String password){
		// pass the remote server's status and content type on, and release its connection when done
		try (HttpResult result = httpRequester.sendRequest(remoteUrl, "", "GET", "*/*", username, password)) {
			response.setStatus(result.status());
			String contentType = result.contentType();
			if (!contentType.isEmpty()) {
				response.setContentType(contentType);
			}
			IOUtils.copy(result.body(), response.getOutputStream());
		} catch (IOException e) {
			logger.error(e.getLocalizedMessage());
			if (!response.isCommitted()) {
				response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
			}
		}
	}
}
