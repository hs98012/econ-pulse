package com.econpulse.popular.application.port;

public interface TermViewDeduplicator {

    /**
     * Marks the viewer's view of the term and reports whether it is the first one inside the
     * configured deduplication window.
     *
     * @return true when the view should be counted, false when it repeats a recent view
     * @throws PopularTermStoreException with {@code UNAVAILABLE} when the backing store fails
     */
    boolean markFirstView(long economicTermId, String viewerKey);
}
