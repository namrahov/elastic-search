package com.boot.elasticsearch.controller;

import com.boot.elasticsearch.document.Product;
import com.boot.elasticsearch.dto.ProductSearchResponse;
import com.boot.elasticsearch.repository.ProductRepository;
import com.boot.elasticsearch.service.ProductSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductSearchService productSearchService;
    private final ProductRepository productRepository;

    /**
     * eBay-style search.
     *
     * GET /api/products/search?q=iphone&page=1&size=20&sort=relevance
     *
     * sort values: relevance (default), price_asc, price_desc, sold_desc
     */
    @GetMapping("/search")
    public ResponseEntity<ProductSearchResponse> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "relevance") String sort) {

        return ResponseEntity.ok(productSearchService.search(q, page, size, sort));
    }

    /** Index a single product (useful for manual testing). */
    @PostMapping
    public ResponseEntity<Product> index(@RequestBody Product product) {
        return ResponseEntity.ok(productRepository.save(product));
    }
}
