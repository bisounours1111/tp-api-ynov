# Catalogue API

REST API for a product catalogue, built with Spring Boot 3.5 and Java 17. It started as a deliberately flawed API; [AUDIT.md](AUDIT.md) lists every problem found and how each one was fixed.

## Run it

Requirements: Java 17+ and Maven.

```bash
mvn spring-boot:run
```

The API listens on `http://localhost:8088`. The database is an in-memory H2, reset on every start and seeded with 5 products.

Run the tests:

```bash
mvn test
```

## Accounts

The API uses HTTP Basic authentication.

| User | Default password | Role | Environment variable |
|---|---|---|---|
| `user` | `user-dev` | `USER` | `APP_USER_PASSWORD` |
| `admin` | `admin-dev` | `ADMIN` | `APP_ADMIN_PASSWORD` |

The default passwords are for local development only. Set the environment variables anywhere else:

```bash
APP_USER_PASSWORD=… APP_ADMIN_PASSWORD=… mvn spring-boot:run
```

## Endpoints

All routes are under `/api/v1/produits`. Product ids are UUIDs.

| Method | Route | Access | Success | Errors |
|---|---|---|---|---|
| `GET` | `/api/v1/produits` | public | 200 | 400 |
| `GET` | `/api/v1/produits/{id}` | public | 200, 304 | 400, 404 |
| `POST` | `/api/v1/produits` | `ADMIN` | 201 + `Location` | 400, 409, 415 |
| `PUT` | `/api/v1/produits/{id}` | `ADMIN` | 200 | 400, 404, 409, 412, 428 |
| `DELETE` | `/api/v1/produits/{id}` | `ADMIN` | 204 | 404 |
| `POST` | `/api/v1/produits/{id}/sorties-stock` | `USER` or `ADMIN` | 200 | 400, 404, 422 |
| `GET` | `/api/v1/produits/statistiques` | `ADMIN` | 200 | |

Anonymous calls to a protected route return 401; a user without the right role gets 403.

### List, search, sort, paginate

```bash
curl 'http://localhost:8088/api/v1/produits?categorie=ecrans&q=incurve&sort=prixUnitaire,desc&page=0&size=20'
```

- `categorie`: exact category. `q`: text contained in the name, case-insensitive.
- `sort`: `nomProduit`, `reference`, `prixUnitaire`, `stock`, `categorie` or `dateCreation`, with `asc` or `desc`. Default: `reference,asc`.
- `size`: 20 by default, 100 at most.

Response:

```json
{
  "content": [
    {
      "id": "6b6f192a-1564-4b68-bfc6-197727c2c07f",
      "nomProduit": "Ecran 34 pouces incurve",
      "reference": "ECRAN-04",
      "prixUnitaire": 399.0,
      "stock": 4,
      "categorie": "ecrans",
      "dateCreation": "2026-09-02T12:45:00Z",
      "statut": "EN_VENTE"
    }
  ],
  "page": { "size": 20, "number": 0, "totalElements": 1, "totalPages": 1 }
}
```

The supplier price (`prixAchat`) is accepted as input but never returned.

### Create a product

```bash
curl -i -u admin:admin-dev -H 'Content-Type: application/json' \
  -d '{"nomProduit":"Webcam HD","reference":"WEBCAM-06","prixUnitaire":39.9,"prixAchat":15,"stock":10,"categorie":"video","statut":"EN_VENTE"}' \
  http://localhost:8088/api/v1/produits
```

`statut` is `EN_VENTE` or `RETIRE`. A product on sale becomes `EPUISE` when its stock reaches 0, and goes back to `EN_VENTE` when restocked. `RETIRE` is kept whatever the stock.

### Update a product (optimistic locking)

Every product read returns an `ETag` header holding its version. A `PUT` must send it back in `If-Match`, so that it never overwrites a change made in the meantime:

```bash
curl -i http://localhost:8088/api/v1/produits/{id}          # ETag: "0"
curl -i -u admin:admin-dev -X PUT -H 'If-Match: "0"' -H 'Content-Type: application/json' \
  -d '{"nomProduit":"Webcam HD","reference":"WEBCAM-06","prixUnitaire":34.9,"prixAchat":15,"stock":10,"categorie":"video","statut":"EN_VENTE"}' \
  http://localhost:8088/api/v1/produits/{id}
```

- No `If-Match`: 428. Outdated `ETag`: 412, read the product again and retry.
- A `GET` with `If-None-Match: "0"` returns 304 without a body while the product is unchanged.

### Take stock out

```bash
curl -u user:user-dev -H 'Content-Type: application/json' -d '{"quantite":3}' \
  http://localhost:8088/api/v1/produits/{id}/sorties-stock
```

The decrement is atomic: concurrent calls can never take the stock below zero. Not enough stock returns 422.

## Errors

Every error follows [RFC 9457 Problem Details](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`), never with a stack trace or an internal class name:

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Produit introuvable",
  "instance": "/api/v1/produits/00000000-0000-0000-0000-000000000000"
}
```

Validation errors (400) add the list of invalid fields in `erreurs`.

## Documentation

- Swagger UI: http://localhost:8088/swagger-ui.html
- OpenAPI contract: http://localhost:8088/v3/api-docs (JSON) or `/v3/api-docs.yaml`
- Exported contract: [docs/openapi.yaml](docs/openapi.yaml)

To log in from Swagger UI, use the **Authorize** button with one of the accounts above.

## Project layout

```
src/main/java/fr/ynov/catalogue
├── config/        security (roles, HTTP Basic) and OpenAPI
├── controller/    REST routes and Problem Details error handling
├── dto/           request and response records (the JPA entity is never exposed)
├── model/         Produit entity and StatutProduit enum
├── repository/    Spring Data repository and search filters
└── service/       business rules
src/test/java/fr/ynov/catalogue
└── one test class per audit priority (P1 security, P2 REST contract, P3 robustness, P4 quality)
```
