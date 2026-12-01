package org.opengeoportal.download;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionIdListener;
import jakarta.servlet.http.HttpSessionListener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Drops a session's download and image requests when the session ends, so the registry doesn't
 * grow forever, and follows the session when its id changes (as it does at login). Spring Boot
 * registers it with the servlet container because it is a bean.
 */
@Component
public class RequestStatusSessionListener implements HttpSessionListener, HttpSessionIdListener {

	final Logger logger = LoggerFactory.getLogger(this.getClass());

	private final RequestStatusManager requestStatusManager;

	public RequestStatusSessionListener(RequestStatusManager requestStatusManager) {
		this.requestStatusManager = requestStatusManager;
	}

	@Override
	public void sessionDestroyed(HttpSessionEvent httpSessionEvent) {
		String sessionId = httpSessionEvent.getSession().getId();
		requestStatusManager.removeRequestsBySessionId(sessionId);
		logger.debug("Removing Status info for session: " + sessionId);
	}

	@Override
	public void sessionIdChanged(HttpSessionEvent event, String oldSessionId) {
		requestStatusManager.moveRequestsToSession(oldSessionId, event.getSession().getId());
	}
}
