package org.opengeoportal.download;

import java.util.UUID;

import org.opengeoportal.proxy.ImageRequest;

public interface RequestStatusManager {

	void addDownloadRequest(DownloadRequest downloadRequest);

	void removeRequestsBySessionId(String sessionId);

	/** For when a session gets a new id, e.g. at login. */
	void moveRequestsToSession(String oldSessionId, String newSessionId);

	DownloadRequest getDownloadRequest(UUID requestId);

	void addImageRequest(UUID requestId, String sessionId,
			ImageRequest imageRequest);

	ImageRequest getImageRequest(UUID fromString);

}
