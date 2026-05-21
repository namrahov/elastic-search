package com.boot.elasticsearch.service;

import com.boot.elasticsearch.document.Product;
import com.boot.elasticsearch.dto.ProductSearchResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.client.elc.NativeQueryBuilder;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductSearchService {

    private final ElasticsearchOperations elasticsearchOperations;

    /**
     * @param query   search term (e.g. "iphone 15 pro")
     * @param page    1-based page number
     * @param size    items per page (1–100)
     * @param sortBy  "relevance" | "price_asc" | "price_desc" | "sold_desc"
     */
    public ProductSearchResponse search(String query, int page, int size, String sortBy) {
        page = Math.max(1, page);
        size = (size < 1 || size > 100) ? 20 : size;

        NativeQueryBuilder queryBuilder = NativeQuery.builder()
                .withQuery(q -> q
                        .multiMatch(m -> m
                                .query(query)
                                // title gets 3× weight, category/brand get 2×
                                .fields("title^3", "category^2", "brand^2", "description", "seller")
                                .type(TextQueryType.BestFields)
                                .fuzziness("AUTO")
                        )
                )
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

    private void applySort(NativeQueryBuilder builder, String sortBy) {
        if (sortBy == null) return;
        switch (sortBy) {
            case "price_asc"  -> builder.withSort(Sort.by(Sort.Direction.ASC,  "price"));
            case "price_desc" -> builder.withSort(Sort.by(Sort.Direction.DESC, "price"));
            case "sold_desc"  -> builder.withSort(Sort.by(Sort.Direction.DESC, "soldCount"));
            // "relevance" (default) → no explicit sort, ES scores by _score
        }
    }
}
