package com.boot.elasticsearch.dto;

import com.boot.elasticsearch.document.Product;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class ProductCursorResponse {

    private String query;
    private int size;
    /** Pass back as "cursor" to get the next items; null when there are no more. */
    private String nextCursor;
    private List<Product> items;
}
