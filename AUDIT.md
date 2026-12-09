# `catalogue-api` audit

Reference: *Webservices* course (Utopios), section 02 "REST APIs", and OWASP API Security Top 10 (2023).
Scope: `ProduitController`, `ProduitService`, `Produit`, `application.properties`.

Current Richardson maturity level: **between 0 and 1**. URIs contain verbs, almost everything returns 200, and `POST` is used as a catch-all. The course targets **level 2**.

---

## 1. Endpoint inventory

| # | Current endpoint | Problems | Recommended target |
|---|---|---|---|
| E1 | `GET /api/getAllProduits` | verb in URI, whole collection returned without pagination, entity exposed | `GET /api/v1/produits?page=0&size=20` |
| E2 | `GET /api/getProduitById?id=` | verb, id in query param, 200 on error | `GET /api/v1/produits/{id}` |
| E3 | `POST /api/createProduit` | verb, 200 instead of 201 + `Location`, `status/message/data` envelope | `POST /api/v1/produits` |
| E4 | `POST /api/updateProduit` | verb, POST instead of PUT/PATCH, id in body, creates when id is missing | `PUT` or `PATCH /api/v1/produits/{id}` |
| E5 | `GET /api/deleteProduit?id=` | **delete via GET** (a safe method), 200 + plain text | `DELETE /api/v1/produits/{id}` → 204 |
| E6 | `POST /api/searchProduits` | search via POST with a body, filtering done in memory | `GET /api/v1/produits?categorie=…&q=…` |
| E7 | `GET /api/Produit/decrementerStock?id=&qte=` | **update via GET**, verb, uppercase, singular | `POST /api/v1/produits/{id}/sorties-stock` |
| E8 | `GET /api/tout` | not a domain name, configuration leak, whole collection | remove; `GET /api/v1/produits/statistiques` restricted to a role |

---

## 2. Findings

Severity: 🔴 critical (security or data integrity) · 🟠 major (REST contract broken) · 🟡 minor

### A. Resources and URIs

- **A1 🟠 Verbs in URIs** (E1 to E7): `getAllProduits`, `createProduit`, `deleteProduit`, etc. Course rule: *nouns, not verbs* (`POST /createOrder` → `POST /orders`).
- **A2 🟠 Identifier in query param** (E2, E5, E7): `?id=42`. Rule: *identifier in the path* (`/orders/42`).
- **A3 🟡 Inconsistent singular and casing**: `/api/Produit/...` is uppercase and singular, while the other routes are plural or have no resource name. Rule: *plural, lowercase, kebab-case*.
- **A4 🟠 Business action as a verb** (E7): `decrementerStock`. Rule: *business action as a sub-resource* (`/orders/42/cancelOrder` → `/orders/42/cancellation`), so here `POST /produits/{id}/sorties-stock`.
- **A5 🟡 Catch-all endpoint** (E8 `/tout`): it models no resource of the domain.

### B. HTTP methods: safety and idempotency

- **B1 🔴 `GET` that deletes** (E5): `GET` must be **safe**. A crawler, a browser prefetch or a proxy replay is enough to wipe products.
- **B2 🔴 `GET` that changes stock** (E7): same problem, and the call is **not idempotent**. Every replay or cached call removes stock again.
- **B3 🟠 `POST` for updates** (E4): use `PUT` (idempotent, full replacement) or `PATCH` (partial).
- **B4 🟠 `POST` for search** (E6): a read uses `GET` with filters as query params, which makes it cacheable and bookmarkable.

### C. Status codes

- **C1 🔴 200 with an error in the body** (E2): `{"status":"error", ...}` is returned with 200. This is the anti-pattern the course names (*200 OK with `success:false`*). It should be **404**.
- **C2 🟠 Creation returns 200** (E3): it should be **201 Created + `Location: /api/v1/produits/{id}` header**.
- **C3 🟠 Delete returns 200 with plain text** (E5): it should be **204 No Content**. An unknown id also returns "Produit supprime": `deleteById` does not throw in Spring Data 3, so the response lies.
- **C4 🟠 500 on a missing resource** (E7): `findById(id).get()` throws `NoSuchElementException`, which gives a 500 instead of a **404**.
- **C5 🟠 No 422 on business rule violations** (E7): stock can go below zero, with a negative `qte` or one greater than the stock. It should be **422** (business rule violated) or **409**.
- **C6 🟡 No 400 on invalid input**: without validation (see D2), a negative price or an empty name goes through with 200.

### D. Exposed model: DTOs and validation

- **D1 🔴 JPA entity exposed directly** (E1 to E4, E6, E8), both as input and output. The course states it explicitly: *never expose a JPA entity* (OWASP **API3**, mass assignment and field leakage).
  - **Mass assignment**: the client sets `id`, `dateCreation` and `statutCode`. A `POST /createProduit` with `"id": 1` **overwrites product 1**, because `save()` performs a merge.
  - **Field leakage**: `prixAchat`, i.e. the supplier price and therefore the margin, is sent to every client.
- **D2 🟠 No validation**: no `spring-boot-starter-validation`, no `@Valid`, no constraints (`@NotBlank`, `@Positive`, `@PositiveOrZero`…). The reference is not unique and stock can become negative.
- **D3 🟠 Update without an id in the path** (E4): without an `id` in the body, `save()` **creates** a new product. A `PUT /produits/{id}` must return 404 when the resource does not exist.
- **D4 🟡 Inconsistent response envelopes**: depending on the endpoint, you get the entity, `Map{status,message,data}`, `Map{status,stock_restant}`, plain text or `Object`. The contract is not predictable. Use typed DTOs and no `Object`/`Map` return types.

### E. Error format: Problem Details (RFC 9457)

- **E1 🟠 Custom error format** (E2): use `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`. Enable `spring.mvc.problemdetails.enabled=true` and add a `@RestControllerAdvice`.
- **E2 🔴 Internal information leak** (OWASP **API8**, security misconfiguration):
  - `server.error.include-stacktrace=always` and `include-exception=true` expose the full stack trace and internal class names on every 500.
  - E2 returns `e.toString()`, for example `java.util.NoSuchElementException: No value present`, i.e. an internal class name.

### F. Security

- **F1 🔴 Configuration leak** (E8 `/tout`): the JDBC URL, the database technical user and the Java version are public. That is free reconnaissance for an attacker (**API8**).
- **F2 🔴 No authentication or authorization**: anyone can create, update or delete. The course requires authorization **by role and by object**, for example delete restricted to `ADMIN` (OWASP **API1/API5**).
- **F3 🟠 Guessable sequential identifiers** (`IDENTITY`: 1, 2, 3…): trivial enumeration. The course recommends **UUIDs** against BOLA (**API1**).
- **F4 🟠 Sensitive statistics exposed**: `valeurStockAuPrixAchat` is confidential business data, and it is public.

### G. Pagination, filtering, sorting

- **G1 🟠 Whole collections returned** (E1, E6, E8). Rule: *never return a whole collection*, and always cap the page size (OWASP **API4**, resource consumption).
- **G2 🟠 In-memory filtering** (E6): `findAll()` followed by a Java loop. It does not scale. Do it in the database (derived queries or `Specification`).
- **G3 🟡 No sorting**: support `?sort=-prixUnitaire,nomProduit`, for example.

### H. Caching and concurrency

- **H1 🟠 Lost updates** (E4, E7): no `ETag` and no `@Version`. Two clients updating in parallel overwrite each other, and E7's read-modify-write has a race condition on stock. Use `@Version` + `ETag`/`If-Match` → **412**.
- **H2 🟡 No conditional caching** on `GET`s: add an `ETag` → 304.

### I. Versioning, documentation, contract

- **I1 🟠 No versioning**: prefix with `/api/v1/…`. Renaming the routes is a **breaking change**, so this is the moment to introduce `v1`.
- **I2 🟠 No OpenAPI contract**: no springdoc and no Swagger UI, while the course lists it as a deliverable.

### J. Points outside the course reference (general good practice)

- **J1 🟡 Inconsistent JSON naming**: `prix_unitaire` in snake_case next to `prixAchat` in camelCase.
- **J2 🟡 Magic code**: `statutCode` 1/2/3. Use an enum serialized as text (`EN_VENTE`, `EPUISE`, `RETIRE`). Also, `epuise` is not kept in sync with `stock == 0`.
- **J3 🟡 Date stored as a `String` in a local format** `"dd/MM/yyyy HH'h'mm"`: not sortable and not interoperable. Use `Instant`/`OffsetDateTime` serialized as ISO 8601.
- **J4 🟡 Logic in the controller**: E5, E7 and E8 call the repository directly, bypassing the service. On top of that: field injection with `@Autowired`, and `service.modifier` returns a `ResponseEntity` (HTTP layer leaking into the service).

---

## 3. Summary and priorities

| Priority | Findings | Why first |
|---|---|---|
| **P1 security and integrity** | B1, B2, D1 (mass assignment), E2, F1, F2 | data loss, information leak, overwritten products |
| **P2 REST contract** | A1–A4, B3, B4, C1–C5, I1 | explicit grading criteria of the course (URI and method conventions) |
| **P3 robustness** | D2, D3, E1, G1, G2, H1 | validation, Problem Details, pagination, concurrency |
| **P4 quality** | D4, F3, G3, H2, I2, J1–J4 | clean contract, documentation, naming |

### Remediation status

- **P1 done** (branch `fix/p1-security`), covered by `SecuriteP1Test` (19 tests):
  - B1, B2: delete is `DELETE`, stock decrement is `POST` and rejects quantities ≤ 0 or above stock (422).
  - D1: request/response DTOs; `id` and `dateCreation` are server-controlled, `prixAchat` is never returned; update returns 404 instead of creating.
  - E2: no stack trace, exception name or internal message; errors use Problem Details (`application/problem+json`).
  - F1: `/tout` no longer returns the configuration.
  - F2: Spring Security with HTTP Basic: catalogue reads are public, stock decrement needs `USER` or `ADMIN`, writes and statistics need `ADMIN`, everything else is denied. Passwords come from `APP_USER_PASSWORD` / `APP_ADMIN_PASSWORD` (dev defaults only).
- **P2 done** (branch `fix/p2-rest-contract`), covered by `ContratRestP2Test` (17 tests). The old routes are removed: this is a breaking change, hence the `v1` prefix.

  | Old route | New route | Success code |
  |---|---|---|
  | `GET /api/getAllProduits` | `GET /api/v1/produits` | 200 |
  | `POST /api/searchProduits` | `GET /api/v1/produits?categorie=…&q=…` | 200 |
  | `GET /api/getProduitById?id=` | `GET /api/v1/produits/{id}` | 200, 404 |
  | `POST /api/createProduit` | `POST /api/v1/produits` | 201 + `Location` |
  | `POST /api/updateProduit` | `PUT /api/v1/produits/{id}` | 200, 404 |
  | `GET /api/deleteProduit?id=` | `DELETE /api/v1/produits/{id}` | 204, 404 |
  | `GET /api/Produit/decrementerStock?id=&qte=` | `POST /api/v1/produits/{id}/sorties-stock` with `{"quantite": n}` | 200, 404, 422 |
  | `GET /api/tout` | `GET /api/v1/produits/statistiques` (`ADMIN`) | 200 |

  Responses are now the resource itself, without the `status/message/data` envelope. Malformed JSON returns 400 and a wrong `Content-Type` returns 415.
- **P3 done** (branch `fix/p3-robustness`), covered by `RobustesseP3Test` (17 tests):
  - D2: Bean Validation on every input (`@NotBlank`, `@Positive`, `@Min/@Max`…). Invalid input returns 400 with the list of invalid fields. `reference` is unique: a duplicate returns 409.
  - D3: done in P1/P2 (`PUT` on an unknown id returns 404).
  - E1: every error is `application/problem+json`, including validation errors, unknown sort fields (400), conflicts (409) and unexpected errors (500 with a generic message, details only in the server logs).
  - G1: the list is paginated (`?page=0&size=20&sort=nomProduit,asc`), 20 items by default, never more than 100. Response format: `{"content": [...], "page": {size, number, totalElements, totalPages}}`.
  - G2: filtering runs in the database (JPA `Specification`); `%` and `_` typed by the client are escaped.
  - H1: `@Version` on `Produit`, exposed as `ETag`. `PUT` requires `If-Match` (428 without it, 412 if stale). The stock decrement is a single atomic `UPDATE … WHERE stock >= quantite`: 10 parallel decrements of 1 on a stock of 4 give exactly 4 × 200 and 6 × 422, final stock 0.
  - Change from P2: a quantity ≤ 0 in a stock decrement is now an invalid input (400) instead of a business rule violation (422). "Stock insuffisant" is still 422.
- **P4 done** (branch `fix/p4-quality`), covered by `QualiteP4Test` (19 tests):
  - D4: every endpoint returns a typed DTO (`ProduitResponse`, `Page<ProduitResponse>`, `StatistiquesResponse`) or a Problem Details error; no `Map` or `Object` left.
  - F3: ids are UUIDs. An old numeric id returns 400.
  - F4: already covered by P1 (statistics are `ADMIN` only).
  - G3: sorting with `?sort=champ,asc|desc`, default `reference,asc`. Only public fields are sortable: sorting on `prixAchat` returns 400, since it would leak the order of a hidden field.
  - H2: `GET /produits/{id}` with `If-None-Match` equal to the current `ETag` returns 304 without a body. Public reads send `Cache-Control: no-cache` (store, then revalidate); authenticated responses keep Spring Security's `no-store`.
  - I2: springdoc. Contract at `/v3/api-docs` (JSON) and `/v3/api-docs.yaml`, UI at `/swagger-ui.html`, every endpoint documented with its status codes and the `basicAuth` scheme. Exported contract: `docs/openapi.yaml`.
  - J1: JSON in camelCase everywhere (`prix_unitaire` → `prixUnitaire`).
  - J2: `statut` is an enum (`EN_VENTE`, `EPUISE`, `RETIRE`) serialized as text. `EN_VENTE`/`EPUISE` follow the stock (including in the atomic stock decrement); `RETIRE` is kept whatever the stock.
  - J3: `dateCreation` is an `Instant`, serialized in ISO 8601 UTC (`2026-09-01T07:00:00Z`), and sortable.
  - J4: constructor injection; the controller only calls the service, the service no longer returns `ResponseEntity`.

All findings are now fixed. Full suite: 68 tests (P1 16, P2 17, P3 16, P4 19). One P3 test moved to P4 (sorting).

Explicit grading criteria from the course:
1. URI and method conventions respected → **not compliant** (A1–A4, B1–B4)
2. No JPA entity exposed → **not compliant** (D1)
3. Object-level authorization tests → **missing** (F2), and the project has no tests at all
