package com.boot.elasticsearch.controller;

import com.boot.elasticsearch.document.Product;
import com.boot.elasticsearch.dto.ProductCursorResponse;
import com.boot.elasticsearch.dto.ProductSearchResponse;
import com.boot.elasticsearch.repository.ProductRepository;
import com.boot.elasticsearch.service.ProductSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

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
     * sort values: relevance (default), price_asc, price_desc, sold_desc, newest
     */
    @GetMapping("/search")
    public ResponseEntity<ProductSearchResponse> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "1")  int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "relevance") String sort) {

        return ResponseEntity.ok(productSearchService.search(q, page, size, sort));
    }

    /**
     * Same search with a cursor instead of page numbers (infinite scroll), newest products first by default.
     *
     * GET /api/products/search/cursor?q=iphone&size=20&sort=newest
     * then repeat with &cursor={nextCursor} until nextCursor is null
     */
    @GetMapping("/search/cursor")
    public ResponseEntity<ProductCursorResponse> searchByCursor(
            @RequestParam String q,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(required = false) String cursor) {

        return ResponseEntity.ok(productSearchService.searchByCursor(q, size, sort, cursor));
    }

    /** Index a single product (useful for manual testing). */
    @PostMapping
    public ResponseEntity<Product> index(@RequestBody Product product) {
        if (product.getCreatedAt() == null) {
            product.setCreatedAt(Instant.now());
        }
        return ResponseEntity.ok(productRepository.save(product));
    }

    /** Replace a product; fields missing from the body are removed, createdAt is kept. */
    @PutMapping("/{id}")
    public ResponseEntity<Product> update(@PathVariable String id, @RequestBody Product product) {
        return productRepository.findById(id)
                .map(existing -> {
                    product.setId(id);
                    product.setCreatedAt(existing.getCreatedAt());
                    return ResponseEntity.ok(productRepository.save(product));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        if (!productRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        productRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
