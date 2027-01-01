package com.boot.elasticsearch.service;

import com.boot.elasticsearch.document.Product;
import com.boot.elasticsearch.dto.ProductCursorResponse;
import com.boot.elasticsearch.dto.ProductSearchResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.ResourceNotFoundException;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.client.elc.NativeQueryBuilder;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductSearchService {

    /** How long a cursor stays valid; every request renews it. */
    private static final Duration CURSOR_TTL = Duration.ofMinutes(5);

    private final ElasticsearchOperations elasticsearchOperations;

    /**
     * @param query   search term (e.g. "iphone 15 pro")
     * @param page    1-based page number
     * @param size    items per page (1–100)
     * @param sortBy  "relevance" | "price_asc" | "price_desc" | "sold_desc" | "newest"
     */
    public ProductSearchResponse search(String query, int page, int size, String sortBy) {
        page = Math.max(1, page);
        size = normalizeSize(size);

        NativeQueryBuilder queryBuilder = matching(query)
                .withPageable(PageRequest.of(page - 1, size));

        applySort(queryBuilder, sortBy);

        SearchHits<Product> hits = elasticsearchOperations.search(queryBuilder.build(), Product.class);

        List<Product> items = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .toList();

        long totalHits = hits.getTotalHits();
        int totalPages = (int) Math.ceil((double) totalHits / size);

        return ProductSearchResponse.builder()
                .query(query)
                .page(page)
                .size(size)
                .totalHits(totalHits)
                .totalPages(totalPages)
                .items(items)
                .build();
    }

    /**
     * Same search, but continues from a cursor instead of a page number, so it has no
     * 10 000 result limit and no duplicates when products are added in between.
     *
     * @param cursor "nextCursor" of the previous response, or null for the first items;
     *               query and sortBy must stay the same while following a cursor
     */
    public ProductCursorResponse searchByCursor(String query, int size, String sortBy, String cursor) {
        size = normalizeSize(size);
        SearchCursor position = (cursor == null || cursor.isBlank()) ? null : decodeCursor(cursor, query, sortBy);

        String pitId = position != null
                ? position.pitId()
                : elasticsearchOperations.openPointInTime(
                        elasticsearchOperations.getIndexCoordinatesFor(Product.class), CURSOR_TTL);

        NativeQueryBuilder queryBuilder = matching(query)
                .withPointInTime(new Query.PointInTime(pitId, CURSOR_TTL))
                // one extra item tells whether there is anything left after this response
                .withPageable(PageRequest.of(0, size + 1))
                .withTrackTotalHits(false);

        applySort(queryBuilder, sortBy);
        if (queryBuilder.getSort() == null) {
            // search_after needs an explicit sort; Elasticsearch adds the _shard_doc tiebreaker itself
            queryBuilder.withSort(Sort.by(Sort.Direction.DESC, "_score"));
        }
        if (position != null) {
            queryBuilder.withSearchAfter(position.searchAfter());
        }

        SearchHits<Product> result;
        try {
            result = elasticsearchOperations.search(queryBuilder.build(), Product.class);
        } catch (ResourceNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.GONE, "Cursor expired, start the search again", e);
        }
        List<SearchHit<Product>> hits = result.getSearchHits();

        // Elasticsearch may return a new point in time id; the latest one must be used
        String latestPitId = result.getPointInTimeId() != null ? result.getPointInTimeId() : pitId;
        String nextCursor = null;
        if (hits.size() > size) {
            hits = hits.subList(0, size);
            nextCursor = new SearchCursor(latestPitId, query, sortBy, hits.getLast().getSortValues()).encode();
        } else {
            elasticsearchOperations.closePointInTime(latestPitId);
        }

        return ProductCursorResponse.builder()
                .query(query)
                .size(size)
                .nextCursor(nextCursor)
                .items(hits.stream().map(SearchHit::getContent).toList())
                .build();
    }

    private SearchCursor decodeCursor(String value, String query, String sortBy) {
        SearchCursor cursor;
        try {
            cursor = SearchCursor.decode(value);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cursor", e);
        }
        if (!query.equals(cursor.query()) || !sortBy.equals(cursor.sortBy())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cursor belongs to a different search");
        }
        return cursor;
    }

    private int normalizeSize(int size) {
        return (size < 1 || size > 100) ? 20 : size;
    }

    private NativeQueryBuilder matching(String query) {
        return NativeQuery.builder()
                .withQuery(q -> q
                        .multiMatch(m -> m
                                .query(query)
                                // title gets 3× weight, category/brand get 2×
                                .fields("title^3", "category^2", "brand^2", "description", "seller")
                                .type(TextQueryType.BestFields)
                                .fuzziness("AUTO")
                        )
                );
    }

    private void applySort(NativeQueryBuilder builder, String sortBy) {
        if (sortBy == null) return;
        switch (sortBy) {
            case "price_asc"  -> builder.withSort(Sort.by(Sort.Direction.ASC,  "price"));
            case "price_desc" -> builder.withSort(Sort.by(Sort.Direction.DESC, "price"));
            case "sold_desc"  -> builder.withSort(Sort.by(Sort.Direction.DESC, "soldCount"));
            // products without createdAt come last
            case "newest"     -> builder.withSort(Sort.by(Sort.Direction.DESC, "createdAt"));
            // "relevance" (default) → no explicit sort, ES scores by _score
        }
    }
}
