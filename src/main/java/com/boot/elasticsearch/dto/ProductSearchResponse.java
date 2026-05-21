package com.boot.elasticsearch.dto;

import com.boot.elasticsearch.document.Product;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class ProductSearchResponse {

    private String query;
    private int page;
    private int size;
    private long totalHits;
    private int totalPages;
    private List<Product> items;
}
