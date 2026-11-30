package org.opengeoportal.search;

import java.util.ArrayList;
import java.util.List;

/**
 * What the stubbed Solr client returns. Tests set records or metadata in a {@code @BeforeEach} and
 * call {@link #clear()} so state doesn't leak between tests sharing the Spring context.
 */
public class StubSearchResults {
    private final List<OGPRecord> records = new ArrayList<>();
    private MetadataRecord metadata;

    public void clear() {
        records.clear();
        metadata = null;
    }

    public void setRecords(List<? extends OGPRecord> layers) {
        records.clear();
        records.addAll(layers);
    }

    public void setMetadata(MetadataRecord metadataRecord) {
        this.metadata = metadataRecord;
    }

    /** A fresh mutable copy each time, like Solr results: {@code @PostFilter} removes entries in place. */
    List<OGPRecord> getRecords() {
        return new ArrayList<>(records);
    }

    MetadataRecord getMetadata() {
        return metadata;
    }
}
