package com.boot.elasticsearch.repository;

import com.boot.elasticsearch.document.Product;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface ProductRepository extends ElasticsearchRepository<Product, String> {
}
