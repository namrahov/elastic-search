package com.boot.elasticsearch.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Base64;
import java.util.List;

/**
 * Position in a cursor search, sent to the client as an opaque URL-safe string.
 *
 * @param pitId       point in time the search runs against, so results do not shift between requests
 * @param searchAfter sort values of the last returned item
 */
record SearchCursor(String pitId, String query, String sortBy, List<Object> searchAfter) {

    private static final JsonMapper JSON = JsonMapper.shared();

    String encode() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(JSON.writeValueAsBytes(this));
    }

    /** @throws IllegalArgumentException if the value is not a cursor produced by {@link #encode()} */
    static SearchCursor decode(String value) {
        SearchCursor cursor;
        try {
            cursor = JSON.readValue(Base64.getUrlDecoder().decode(value), SearchCursor.class);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("Malformed cursor", e);
        }
        if (cursor == null || cursor.pitId == null || cursor.searchAfter == null) {
            throw new IllegalArgumentException("Incomplete cursor");
        }
        return cursor;
    }
}
