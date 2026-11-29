# ShopLite — Two-Person Task Split

Binding contract for the EECE 332 ShopLite project (Spring Boot REST API). Both team members build against these exact names.

## Reality check

Submission is Tuesday December 1 at midnight. Every hour goes to the core 21 endpoints, the 8 tested business rules, and the Postman collection. The frontend bonus is out unless everything below is merged and green by Tuesday 12:00.

Priorities:

1. Every one of the 8 business rules passes when the graders try to break it.
2. Every rule has at least one automated test, and all tests pass with `./mvnw test`.
3. Clean layers: Controller → Service → Repository, DTOs at the edge, constructor injection, logic inside entities where it belongs.
4. Both team members can explain every file.

Split: Carla owns **Catalog + Errors + Postman + README** (9 endpoints). Partner owns **Customers + Cart + Checkout + Orders** (12 endpoints).

## Shared contract (Phase 0)

### Step 0.1 — Repo setup

- **Maven** (wrapper `./mvnw`, Maven 3.9.16), **Java 17**, **Spring Boot 3.5.16** (latest 3.x; start.spring.io only offers 4.x now, so the pom was written by hand), group `com.shoplite`, artifact `shoplite`.
- Dependencies: **Spring Web**, **Spring Data JPA**, **Validation**, **H2 Database**. No Lombok: explicit getters and setters.
- `application.properties`: H2 in-memory DB, `spring.jpa.open-in-view=false`, `spring.h2.console.enabled=true`.

### Step 0.2 — Package layout

```
com.shoplite
  entity       Category, Product, Customer, Cart, CartItem, Order, OrderItem, OrderStatus
  repository   one interface per entity
  dto          Java records, requests and responses
  service      business rules + @Transactional
  controller   HTTP only, no logic
  exception    ApiError, ResourceNotFoundException, BusinessRuleException, GlobalExceptionHandler
  config       DataSeeder (demo data)
```

### Step 0.3 — Entities

All money fields are `BigDecimal` with `@Column(precision = 10, scale = 2)`. Every entity has a `protected` no-arg constructor for JPA, a public constructor for real use, and getters. Setters only for fields an update endpoint changes. No `setStatus`, no `setTotal`: state changes go through methods (encapsulation).

| Entity | Owner | Fields | Methods that must exist |
| --- | --- | --- | --- |
| Category | Carla | `Long id`, `String name` (unique, not null) | `getName`, `setName` |
| Product | Carla | `Long id`, `String name`, `String description`, `BigDecimal price`, `int stockQuantity`, `@ManyToOne Category category`, `@Version Long version` | `decreaseStock(int qty)` throws BusinessRuleException if not enough; `increaseStock(int qty)`; setters for name, description, price, stock, category |
| Customer | Partner | `Long id`, `String fullName`, `String email` (unique) | getters only |
| Cart | Partner | `Long id`, `@OneToOne Customer customer`, `@OneToMany(mappedBy="cart", cascade=ALL, orphanRemoval=true) List<CartItem> items` | `addItem(Product, int)` merges if product already there; `updateQuantity(Long productId, int)`; `removeItem(Long productId)`; `clear()`; `getTotal()`; `getItems()` returns an unmodifiable list |
| CartItem | Partner | `Long id`, `@ManyToOne Cart cart`, `@ManyToOne Product product`, `int quantity` | `getSubtotal()` = product price × quantity; `increaseQuantity(int)` |
| Order | Partner | `@Table(name="orders")`, `Long id`, `@ManyToOne Customer customer`, `@Enumerated(STRING) OrderStatus status`, `LocalDateTime createdAt`, `BigDecimal total`, `@OneToMany(mappedBy="order", cascade=ALL) List<OrderItem> items` | `addItem(OrderItem)`; `calculateTotal()`; `ship()` and `cancel()` both throw BusinessRuleException unless status is PLACED |
| OrderItem | Partner | `Long id`, `@ManyToOne Order order`, `@ManyToOne Product product`, `int quantity`, `BigDecimal unitPrice` | `getSubtotal()` = unitPrice × quantity |
| OrderStatus | Partner | enum `PLACED, SHIPPED, CANCELLED` | `canTransitionTo(OrderStatus next)` |

### Step 0.4 — Repositories

- `CategoryRepository`: `existsByNameIgnoreCase(String)`
- `ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product>`: `existsByCategoryId(Long)`
- `CustomerRepository`: `existsByEmailIgnoreCase(String)`
- `CartRepository`: `Optional<Cart> findByCustomerId(Long)`
- `CartItemRepository`: `void deleteByProductId(Long)`
- `OrderRepository`: `List<Order> findByCustomerIdOrderByCreatedAtDescIdDesc(Long)`
- `OrderItemRepository`: `boolean existsByProductId(Long)` (Carla uses it for safe delete; partner writes it)

### Step 0.5 — Error contract

- `ResourceNotFoundException(String message)` → 404
- `BusinessRuleException(String message)` → 409
- Both extend the abstract `ApiException extends RuntimeException`, which declares `abstract HttpStatus getStatus()`. The handler uses one `ApiException` handler and asks the exception for its status (inheritance + polymorphism). Unchecked, so a throw inside `@Transactional` rolls everything back.
- Every error body: `{ "status": 409, "error": "Conflict", "message": "Not enough stock for 'Mouse': requested 5, available 2", "path": "/api/customers/1/checkout" }`
- Messages are specific: name the product, the id, the numbers.

### Step 0.6 — JSON contract

| DTO (record) | Fields |
| --- | --- |
| CategoryRequest / CategoryResponse | `name` / `id, name` |
| ProductRequest / ProductResponse | `name, description, price, stockQuantity, categoryId` / `id, name, description, price, stockQuantity, categoryId, categoryName` |
| PageResponse<T> | `content, page, size, totalElements, totalPages`; built with static factory `PageResponse.from(Page<E>, Function<E, T>)` |
| CustomerRequest / CustomerResponse | `fullName, email` / `id, fullName, email` |
| AddCartItemRequest / UpdateCartItemRequest | `productId, quantity` / `quantity` |
| CartResponse, CartLineResponse | `customerId, items, total` ; `productId, productName, unitPrice, quantity, subtotal` |
| OrderResponse, OrderLineResponse | `id, customerId, status, createdAt, total, items` ; `productId, productName, unitPrice, quantity, subtotal` |

Requests never contain a price, subtotal or total (server-side calculation rule).

### Git rules

1. One branch per task: `feature/catalog`, `feature/errors`, `feature/customers-cart`, `feature/checkout-orders`, `feature/postman-readme`.
2. Before every session: `git checkout main`, `git pull`, then switch to your branch and `git merge main`.
3. Small commits with real messages, not "update".
4. Every pull request is reviewed by the other person before merging.
5. Never edit a file the other person owns without telling them first.

## Carla's tasks

### C1 — Error system (branch `feature/errors`, merge first)

- `ApiError` record: `int status, String error, String message, String path`.
- `ResourceNotFoundException` and `BusinessRuleException`, both extend `RuntimeException`.
- `GlobalExceptionHandler` with `@RestControllerAdvice`, one handler per case, path = `request.getRequestURI()`:
  - `ResourceNotFoundException` → 404
  - `BusinessRuleException` → 409
  - `MethodArgumentNotValidException` → 400, message lists each bad field (`"quantity: must be greater than 0"`)
  - `HttpMessageNotReadableException` → 400
  - `MethodArgumentTypeMismatchException` → 400
  - `PropertyReferenceException` (bad `sort=` field) → 400
  - `DataIntegrityViolationException` → 409
  - `ObjectOptimisticLockingFailureException` → 409
  - `NoResourceFoundException` → 404
  - `Exception` fallback → 500, generic message, never a stack trace

### C2 — Categories (branch `feature/catalog`)

- `CategoryService` with constructor-injected `CategoryRepository` and `ProductRepository` (`private final`).
- `GET /api/categories` → 200 list.
- `POST /api/categories` → 201 + `Location`. `@NotBlank name`, trimmed. Duplicate name (ignore case) → 409.
- `PUT /api/categories/{id}` → 200. Missing → 404. Name taken by another category → 409.
- `DELETE /api/categories/{id}` → 204. Missing → 404. Has products → 409.

### C3 — Products (same branch)

- `ProductRequest`: `@NotBlank name`, `@NotNull @DecimalMin("0.00") price`, `@NotNull @PositiveOrZero stockQuantity`, `@NotNull categoryId`, description optional `@Size(max = 1000)`.
- `POST /api/products` → 201. Unknown `categoryId` → 404.
- `GET /api/products/{id}` → 200 or 404.
- `PUT /api/products/{id}` → 200, full update, same validation.
- `DELETE /api/products/{id}` → 204. If `orderItemRepository.existsByProductId(id)` → 409 "Product appears in orders; set its stock to 0 instead". Otherwise `cartItemRepository.deleteByProductId(id)`, then delete. `@Transactional`.
- Mapping in a private `toResponse(Product)` in the service. Controllers never see entities.

### C4 — Search, pagination, sort (same branch)

- `ProductSpecifications`: `nameContains(String)` (case-insensitive like), `hasCategory(Long)`, `priceAtLeast(BigDecimal)`, `priceAtMost(BigDecimal)`; each returns null when its parameter is null.
- `GET /api/products?name=&categoryId=&minPrice=&maxPrice=&page=0&size=10&sort=price,asc` with `@PageableDefault(size = 10, sort = "id") Pageable`.
- `minPrice > maxPrice` → 400.
- `spring.data.web.pageable.max-page-size=100`.
- Return `PageResponse<ProductResponse>`, not raw `Page`.

### C5 — Demo data

- `DataSeeder implements CommandLineRunner`, `@Profile("!test")`, only if category table is empty. 3 categories, 8 products, realistic prices like 19.99, one product with stock 2.

### C6 — Postman (branch `feature/postman-readme`)

- Variables: `baseUrl`, `categoryId`, `productId`, `customerId`, `orderId`; create requests save returned ids.
- Folder "Main flow": create category → create product → register customer → add to cart → add same product again (merges) → view cart → checkout (201) → view order → order history → cancel → view product (stock restored).
- Folder "Errors": 400 negative price, 404 unknown product, 409 duplicate email, 409 checkout empty cart, 409 not enough stock, 409 ship a cancelled order, 409 delete an ordered product, 409 delete non-empty category.
- Each request asserts its status code. Export to `postman/ShopLite.postman_collection.json`.

### C7 — README

- How to run, how to test, H2 console URL.
- Package structure, one line per layer.
- Where each OOP principle lives.
- Table: 8 business rules → the test proving each.
- Contributions section per person.

## Partner's tasks

### P1 — Customers (branch `feature/customers-cart`)

- `CustomerRequest`: `@NotBlank fullName`, `@NotBlank @Email email`.
- `POST /api/customers` → 201 + `Location`. Trim + lowercase email. Duplicate → 409. Same `@Transactional` method creates an empty `Cart`.
- `GET /api/customers` → 200. `GET /api/customers/{id}` → 200 or 404.

### P2 — Cart (same branch)

- `CartService` with constructor-injected `CustomerRepository`, `CartRepository`, `ProductRepository`.
- `loadCart(customerId)`: missing customer → 404.
- `GET /api/customers/{customerId}/cart` → 200, lines with current price, subtotal, total — all server-computed.
- `POST .../cart/items` `{productId, quantity}`, `@NotNull @Positive quantity`. Missing product → 404. Existing line merges. New total > stock → 409. Returns 201 with cart.
- `PUT .../cart/items/{productId}` `{quantity}`. Not in cart → 404. > stock → 409. 200 with cart.
- `DELETE .../cart/items/{productId}` → 204. Not in cart → 404.

### P3 — Checkout (branch `feature/checkout-orders`)

`CheckoutService.checkout(Long customerId)`, `@Transactional`:

1. Load cart (404 if customer missing). Empty → 409 "Cart is empty".
2. Check ALL lines; collect every product with quantity > stock; any → 409 naming them. Nothing modified yet.
3. `product.decreaseStock(qty)` for each line.
4. Create `Order` PLACED, `createdAt = now`; one `OrderItem` per line copying `product.getPrice()` into `unitPrice`.
5. `order.calculateTotal()` with `BigDecimal.add`, save.
6. `cart.clear()`, save, return `OrderResponse`. Controller: 201 + `Location: /api/orders/{id}`.

### P4 — Orders (same branch)

- `GET /api/customers/{customerId}/orders` → 200 newest first; missing customer → 404.
- `GET /api/orders/{orderId}` → 200 or 404; `@Transactional(readOnly = true)`, map to DTO inside.
- `POST /api/orders/{orderId}/ship` → 200; `order.ship()`; not PLACED → 409.
- `POST /api/orders/{orderId}/cancel` → 200, `@Transactional`; `order.cancel()` then `increaseStock` for each item.
- Transitions live only in `OrderStatus` / `Order`; no `setStatus`.

## Tests (one or more per business rule)

`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`, H2. Shared base class `AbstractIntegrationTest` (Carla): `MockMvc`, `ObjectMapper`, `@BeforeEach` deleting order items, orders, cart items, carts, customers, products, categories in that order; helpers `createCategory()`, `createProduct(price, stock)`, `createCustomer()`. No `@Transactional` on test classes.

| # | Rule | Owner | Test methods |
| --- | --- | --- | --- |
| 1 | Server-side calculation | Partner | `addToCart_ignoresClientPrice_andComputesSubtotalFromDatabase` |
| 2 | Valid inputs | Carla | `createProduct_negativePrice_returns400` |
| 2 | Valid inputs | Partner | `addToCart_zeroQuantity_returns400`, `addToCart_moreThanStock_returns409`, `register_duplicateEmail_returns409` |
| 3 | Money as BigDecimal | Partner | `cartTotal_19_99_times3_isExactly59_97` (use `compareTo`) |
| 4 | Atomic checkout | Partner | `checkout_emptyCart_returns409`, `checkout_oneLineLacksStock_returns409_andChangesNothing`, `checkout_success_reducesStock_createsOrder_emptiesCart` |
| 5 | Price history | Partner | `priceChangeAfterCheckout_doesNotChangeOldOrder` |
| 6 | Workflow | Partner | `ship_placedOrder_returns200`, `ship_cancelledOrder_returns409`, `cancel_shippedOrder_returns409`, `cancel_restoresStock`, unit `OrderTest.cancel_twice_throws` |
| 7 | Safe deletes | Carla | `deleteProduct_inAnOrder_returns409`, `deleteProduct_notOrdered_returns204`, `deleteCategory_withProducts_returns409`, `deleteCategory_empty_returns204` |
| 8 | Clear errors | Carla | `unknownProduct_returns404_withStatusErrorMessagePath`, `malformedJson_returns400_withSameShape`, `businessRuleBreak_returns409_withSameShape` |

Run `./mvnw test` before every merge; a red test never goes to `main`.
