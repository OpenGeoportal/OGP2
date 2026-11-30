package org.opengeoportal.proxy;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface GenericProxy {
	public void proxyRequest(HttpServletRequest request, HttpServletResponse response, String remoteUrl);

    void proxyRequest(HttpServletRequest request,
                      HttpServletResponse response, String remoteUrl, String username, String password);
}
