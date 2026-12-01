# ShopLite

REST API for a small online shop, built with Java 17 and Spring Boot 3.5 for EECE 332 (Object-Oriented Programming).
Customers browse a product catalog, fill a cart and check out. Checkout checks stock, reduces it and records prices in one transaction, so the shop never sells more than it has or charges the wrong amount.

## Run it

Requirements: JDK 17 or newer. Maven is not needed; the wrapper downloads it.

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

- Web interface (bonus): `http://localhost:8080/`
- API: `http://localhost:8080/api/...`
- H2 console: `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:shoplite`, user `sa`, empty password)
- Demo data is loaded at startup: 3 categories and 8 products (the USB-C Hub has stock 2, handy for the out-of-stock demo).

## Test it

```bash
./mvnw test
```

Every test is a full integration test: real Spring context, real H2 database, real HTTP layer through MockMvc. The database is wiped before each test, and no test class is `@Transactional`, so every request commits exactly like in production.

**Postman:** import `postman/ShopLite.postman_collection.json` and run the whole collection with the Collection Runner. The *Main flow* folder creates a category, a product and a customer, fills the cart, checks out, views the order and history, cancels, and checks the stock came back. The *Errors* folder then tries to break every rule. Each request asserts its status code.

## Package structure

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP only: read the request, call a service, pick the status code. No business logic. |
| `service` | Business rules and transactions (`@Transactional`). |
| `repository` | Spring Data interfaces; Spring generates the implementations. |
| `entity` | JPA entities. They guard their own state (`decreaseStock`, `cancel`, ...). |
| `dto` | Java records for requests and responses. Entities never leave the service layer. |
| `exception` | `ApiException` hierarchy and the `GlobalExceptionHandler` that turns every error into the same JSON. |
| `config` | `DataSeeder` demo data. |

Request flow: `Controller → Service → Repository → H2`, with DTOs at the edge.

## Business rules and the tests that prove them

| # | Rule | Tests |
| --- | --- | --- |
| 1 | Server-side calculation: clients send only ids and quantities | `addToCart_ignoresClientPrice_andComputesSubtotalFromDatabase` |
| 2 | Valid inputs: positive quantities within stock, non-negative prices, unique emails | `createProduct_negativePrice_returns400`, `createProduct_negativeStock_andMissingName_listsEveryBadField`, `addToCart_zeroQuantity_returns400`, `addToCart_moreThanStock_returns409`, `register_duplicateEmail_returns409` |
| 3 | Money as `BigDecimal`, never `double` | `cartTotal_19_99_times3_isExactly59_97` |
| 4 | Atomic checkout: all or nothing | `checkout_emptyCart_returns409`, `checkout_oneLineLacksStock_returns409_andChangesNothing`, `checkout_success_reducesStock_createsOrder_emptiesCart` |
| 5 | Price history: an order keeps the price paid | `priceChangeAfterCheckout_doesNotChangeOldOrder` |
| 6 | Workflow: PLACED → SHIPPED or CANCELLED only | `ship_placedOrder_returns200`, `ship_cancelledOrder_returns409`, `cancel_shippedOrder_returns409`, `cancel_restoresStock`, `OrderTest.cancel_twice_throws` |
| 7 | Safe deletes | `deleteProduct_inAnOrder_returns409`, `deleteProduct_notOrdered_returns204`, `deleteProduct_inSomeonesCart_removesCartLineToo`, `deleteCategory_withProducts_returns409`, `deleteCategory_empty_returns204` |
| 8 | Clear errors: same JSON, right status | `unknownProduct_returns404_withStatusErrorMessagePath`, `malformedJson_returns400_withSameShape`, `businessRuleBreak_returns409_withSameShape`, `nonNumericId_returns400_withSameShape`, `unknownEndpoint_returns404_withStatusErrorMessagePath` |

Every error body has the same four fields:

```json
{ "status": 409, "error": "Conflict", "message": "Not enough stock for 'Mouse': requested 5, available 2", "path": "/api/customers/1/checkout" }
```

400 means the request itself is invalid (bad JSON, negative price, quantity 0). 409 means the request is well formed but breaks a rule that depends on current data (not enough stock, duplicate email, wrong order state, deleting something still in use).

## Where the course topics live

| Topic | Where |
| --- | --- |
| Classes and objects | JPA entities in `entity`, one class per domain concept |
| Encapsulation | No `setStatus` or `setTotal`: state changes only through methods such as `Product.decreaseStock`, `Order.ship`, `Order.cancel`. `Cart.getItems()` returns an unmodifiable list. |
| Inheritance | `ResourceNotFoundException`, `BusinessRuleException`, `BadRequestException` extend `ApiException`; every integration test class extends `AbstractIntegrationTest` (`OrderTest` is a plain unit test) |
| Abstract classes | `ApiException` (abstract `getStatus()`), `AbstractIntegrationTest` |
| Polymorphism | `GlobalExceptionHandler.handleApiException` calls `ex.getStatus()` without knowing the concrete subclass |
| Interfaces | Spring Data repositories, `JpaSpecificationExecutor`, `Specification` (functional interface, lambdas in `ProductSpecifications`), `CommandLineRunner` |
| Default and static interface methods | `Specification.allOf(...)` (static) combines filters; the static factories in `ProductSpecifications` |
| Generics (no casting needed) | `PageResponse<T>`, `JpaRepository<Product, Long>`, `PageResponse.from(Page<E>, Function<E, T>)` |
| Exceptions | Unchecked custom hierarchy, so a throw inside `@Transactional` rolls the whole checkout back; one global handler, never a stack trace to the client |
| Immutable objects | DTOs and `ApiError` are records; `BigDecimal` is immutable; unmodifiable collections |
| Collections and streams | `List<CartItem>`, `List<OrderItem>`, stream mapping from entities to DTOs |
| SOLID | **S**: one job per layer. **O**: new search filters are new `Specification` methods, no edits to existing ones. **L**: any `ApiException` subclass works wherever the base is expected. **I**: small, focused repository interfaces. **D**: services depend on repository interfaces, injected through constructors. |
| Dependency injection | Constructor injection everywhere, all dependencies `private final` |
| Web services, JSON, JPA | REST controllers, Jackson-mapped records, Spring Data JPA over H2 (an embedded SQL database, same idea as SQLite) |

## Design choices

- **One application, one database.** The brief requires checkout to change stock, the order and the cart in one transaction. One relational database makes that a single `@Transactional` method.
- **Stateless API.** No HTTP sessions: the cart lives in the database keyed by customer id, so any server instance can answer any request. This is what would let the app run behind a load balancer without sticky sessions.
- **Optimistic locking.** `Product` has a `@Version` field, so two concurrent updates of the same product cannot both win; the loser gets a 409.
- **Specific messages.** Errors name the product, the id and the numbers, e.g. `Not enough stock for 'Mouse': requested 5, available 2`.

### How it would scale

The core version is intentionally one application. If ShopLite grew, the package boundaries already map onto services:

- Active/standby load balancer pair in front of an API gateway, with a backend-for-frontend per client (web, mobile).
- Separate catalog, customer/cart and order services, each owning its database: relational for orders and stock (transactions, joins), a key-value cache in front of the read-heavy catalog.
- After checkout, an `OrderPlaced` event on a message broker would drive shipping preparation and an email notification asynchronously, while the checkout itself stays synchronous.
- Splitting checkout across services would need a saga instead of one database transaction, which is the main reason the core version stays a single application.

## Contributions

| Member | Work |
| --- | --- |
| Carla Jaffal | Project setup and shared entities; error system (`ApiException` hierarchy, `GlobalExceptionHandler`, `ApiError`); categories and products (9 endpoints) with search, pagination and sorting; safe deletes; demo data; shared test base and catalog tests (rules 2, 7, 8); Postman collection; README |
| Yusuf Thaalby | Customers, cart, checkout and orders (12 endpoints); cart, order and order-status logic; tests for rules 1, 3, 4, 5, 6 |
