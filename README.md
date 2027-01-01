# Elasticsearch Product Search

Spring Boot application providing eBay-style paginated product search backed by Elasticsearch.

## Infrastructure

Create a `docker-compose.yml` with the following content and run `docker compose up -d`:

```yaml
services:
  elastic:
    image: docker.elastic.co/elasticsearch/elasticsearch:9.0.0
    ports:
      - 9200:9200
    environment:
      - discovery.type=single-node
      - xpack.security.enabled=false
      - xpack.security.http.ssl.enabled=false

  kibana:
    image: docker.elastic.co/kibana/kibana:9.0.0
    ports:
      - 5601:5601
    depends_on:
      - elastic
    environment:
      - ELASTICSEARCH_HOSTS=http://elastic:9200
```

| Service       | URL                   |
|---------------|-----------------------|
| Elasticsearch | http://localhost:9200 |
| Kibana        | http://localhost:5601 |

## Running the Application

```bash
./gradlew bootRun
```

## Search API

```
GET /api/products/search?q={query}&page={page}&size={size}&sort={sort}
```

| Parameter | Default     | Values                                          |
|-----------|-------------|-------------------------------------------------|
| `q`       | required    | search term                                     |
| `page`    | `1`         | 1-based page number                             |
| `size`    | `20`        | items per page (max 100)                        |
| `sort`    | `relevance` | `relevance`, `price_asc`, `price_desc`, `sold_desc`, `newest` |

### Example requests

```
GET http://localhost:8080/api/products/search?q=iphone&page=1&size=20&sort=relevance
GET http://localhost:8080/api/products/search?q=sony&page=1&size=20&sort=relevance
```

### Example response

```json
{
  "query": "iphone",
  "page": 1,
  "size": 20,
  "totalHits": 1523,
  "totalPages": 77,
  "items": [...]
}
```

## Cursor Search API

Same search for infinite scroll: no page numbers, no 10 000 result limit, and no duplicates when products are added in between.

```
GET /api/products/search/cursor?q={query}&size={size}&sort={sort}&cursor={cursor}
```

`sort` takes the same values as above, but defaults to `newest`.

1. Send the first request without `cursor`.
2. Repeat it with `cursor` set to the `nextCursor` of the response, keeping `q` and `sort` the same.
3. Stop when `nextCursor` is `null`.

```json
{
  "query": "iphone",
  "size": 20,
  "nextCursor": "eyJwaXRJZCI6...",
  "items": [...]
}
```

A cursor is valid for 5 minutes after the last request. An invalid cursor returns `400`, an expired one `410`.

## Sample Data (Kibana Dev Tools)

Open Kibana at http://localhost:5601, go to **Dev Tools → Console**, and run:

```json
POST /products/_doc
{
  "title": "Apple iPhone 15 Pro 256GB Natural Titanium",
  "description": "Latest iPhone with A17 Pro chip, titanium design, and 48MP camera system.",
  "category": "Smartphones",
  "brand": "Apple",
  "price": 999.99,
  "condition": "New",
  "seller": "apple_official",
  "imageUrl": "https://example.com/iphone15pro.jpg",
  "location": "California, US",
  "soldCount": 1240
}

POST /products/_doc
{
  "title": "Sony WH-1000XM5 Wireless Noise Cancelling Headphones Black",
  "description": "Industry-leading noise cancellation with up to 30 hours battery life and multipoint connection.",
  "category": "Headphones",
  "brand": "Sony",
  "price": 279.99,
  "condition": "New",
  "seller": "sony_store",
  "imageUrl": "https://example.com/sony-wh1000xm5.jpg",
  "location": "New York, US",
  "soldCount": 530
}

POST /products/_doc
{
  "title": "Nike Air Max 270 Men's Running Shoes Size 42",
  "description": "Lightweight running shoes with Max Air unit in the heel for all-day comfort.",
  "category": "Shoes",
  "brand": "Nike",
  "price": 89.50,
  "condition": "Used",
  "seller": "kicks_reseller",
  "imageUrl": "https://example.com/nike-airmax270.jpg",
  "location": "Texas, US",
  "soldCount": 87
}
```

## Index a Product

`createdAt` is set to the current time when it is not sent. Products added directly in Kibana without it come last in `sort=newest`.

```
POST /api/products
Content-Type: application/json

{
  "title": "Apple iPhone 15 Pro 256GB",
  "description": "Latest iPhone with A17 Pro chip and titanium design.",
  "category": "Smartphones",
  "brand": "Apple",
  "price": 999.99,
  "condition": "New",
  "seller": "apple_official",
  "location": "California, US",
  "soldCount": 1240
}
```

## Update and Delete a Product

```
PUT /api/products/{id}
DELETE /api/products/{id}
```

`PUT` takes the same body as indexing and replaces the whole product: send every field, missing ones are removed. `createdAt` is kept. `DELETE` returns `204`. Both return `404` when the product does not exist.
