# Product Management

A Java REST API and Thymeleaf web application for managing a shared product catalog. Users can register, authenticate, and create, view, update, delete and filter products.

## Run locally

**Prerequisites:** JDK 17 or newer, Git, and internet access on the first run (to download Maven and dependencies). No separate Maven, Node.js or database installation is required.

1. Clone the repository (or extract the supplied project ZIP and skip cloning).
   ```bash
   git clone <your-repository-url> product-management
   cd product-management
   ```
2. From the project root, start the application.
   - Windows PowerShell: `.\mvnw.cmd spring-boot:run`.
   - Linux/macOS: `./mvnw spring-boot:run`
3. Open [http://localhost:8080](http://localhost:8080), create an account, then sign in.

The embedded H2 database is initialized automatically in `./data/products.mv.db`. The catalog starts empty; any products you create persist across application restarts. Press Ctrl+C in the terminal to stop the app. To reset the local database, stop the application and delete the `data/` directory (**this deletes all accounts and products**).

If port 8080 is already in use, run the wrapper with `-Dspring-boot.run.arguments=--server.port=8081`, then open port 8081 instead.

## Technology and design

- Java 17, Spring Boot, Spring MVC, Thymeleaf, vanilla JavaScript (Fetch API), responsive CSS.
- Spring Security session authentication, BCrypt password hashing, CSRF protection, authenticated authorization.
- Spring Data JPA (Repository Pattern), H2 file database, Jakarta Bean Validation.
- Log4j2 console logging, centralized exception-to-HTTP response mapping.
- Caffeine in-memory cache and Java `CompletableFuture` with a bounded async executor.
- JUnit 5, Mockito, Spring MockMvc and JaCoCo.

```text
Browser → Thymeleaf view → Fetch API
                           ↓
              Spring Security filter chain
                           ↓
                 REST controller → DTO validation
                           ↓
                      Service layer
                 (transactions / cache)
                           ↓
                 Spring Data repository
                           ↓
                         H2
```

Package structure (under `com.example.productmanagement`):

| Package | Responsibility |
| --- | --- |
| config | Spring Security, cache and asynchronous execution |
| controller | REST endpoints and MVC view routing |
| dto | Request validation and immutable API response models |
| entity | JPA persistence models |
| exception | API errors and centralized handlers |
| repository | Database access using Spring Data JPA |
| service | Business logic, transactions, cache and async orchestration |

## API reference

All protected API endpoints require a valid session cookie. State-changing requests also require a CSRF token. JSON request/response examples are below; login is form-urlencoded because it uses Spring Security's authentication filter.

| Method | Path | Access | Purpose / success status |
| --- | --- | --- | --- |
| GET | /api/auth/csrf | Public | Obtain CSRF header name and token, 200 |
| POST | /api/auth/register | Public + CSRF | Register new account, 201 |
| POST | /api/auth/login | Public + CSRF | Authenticate, set session cookie, 200 |
| GET | /api/auth/me | Authenticated | Current username, 200 |
| POST | /api/auth/logout | Authenticated + CSRF | Invalidate session, 204 |
| GET | /api/products | Authenticated | Paginated list and search, 200 |
| GET | /api/products/{id} | Authenticated | Get a product, 200 |
| POST | /api/products | Authenticated + CSRF | Create product, 201 with Location header |
| PUT | /api/products/{id} | Authenticated + CSRF | Update product, 200 |
| DELETE | /api/products/{id} | Authenticated + CSRF | Delete product, 204 |

### Try the REST API (Postman)

Use the same Postman cookie jar throughout (base URL: `http://localhost:8080`).

1. GET `/api/auth/csrf`. Keep the session cookie and copy the returned `token` value.
2. POST `/api/auth/register`, with `Content-Type: application/json`, the CSRF header from step 1 (normally `X-CSRF-TOKEN`), and this body:

   ```json
   {"username":"reviewer","password":"example-password"}
   ```

3. POST `/api/auth/login`, with the same CSRF header and `x-www-form-urlencoded` body parameters `username=reviewer` and `password=example-password`. Keep the new session cookie.
4. GET `/api/auth/csrf` again after login. Use the newly returned token in the CSRF header for later write operations.
5. POST `/api/products` with `Content-Type: application/json` and the CSRF header. Example:

   ```json
   {"name":"Coffee beans","description":"Floral medium roast","price":25.50}
   ```

   Example response:
   ```json
   {
     "id": 1,
     "name": "Coffee beans",
     "description": "Floral medium roast",
     "price": 25.50,
     "createdAt": "2026-01-01T12:00:00Z"
   }
   ```

Search and pagination:

```text
GET /api/products?name=coffee&minPrice=10&maxPrice=50&page=0&size=10
```

Filter fields are optional and combined with AND when provided. Name search is case-insensitive substring matching. Range endpoints are inclusive. Page is zero-based, and size must be between 1 and 100. Results are sorted newest-first. The response includes `content`, `page`, `size`, `totalElements` and `totalPages`.

To update a product, send the same schema as create to `PUT /api/products/{id}`. Its original creation time is preserved. DELETE returns no response body. To sign out, POST `/api/auth/logout` with the CSRF token.

### Errors

Validation failures provide structured field messages:

```json
{
  "status": 400,
  "message": "Validation failed",
  "errors": {"name": "Product name is required"}
}
```

Other expected statuses: 401 unauthenticated or invalid login, 403 access denied/missing CSRF, 404 missing product, 409 duplicate username or database constraint conflict, 500 unexpected failure. Server exceptions are logged without exposing stack traces or passwords in API responses.

## Tests and quality checks

Windows:

```powershell
.\mvnw.cmd clean verify
```

Linux/macOS:

```bash
./mvnw clean verify
```

The suite includes controller unit tests and a full integration test covering registration, login, password hashing, CSRF enforcement, authorization, product CRUD, search, cache invalidation and logout. Tests use a separate in-memory H2 database, so local product data is not modified.

JaCoCo enforces a minimum **60% line coverage** across application classes during `verify`. Open `target/site/jacoco/index.html` for the report. Build a runnable JAR with `./mvnw clean package` (or the Windows equivalent); run it with `java -jar target/product-management-1.0.0.jar`.

## Assumptions and implementation highlights

- The catalog is shared by all registered users, since separate product ownership or administrator roles were not specified. Only authenticated users with the USER role can access product APIs.
- Usernames are case-insensitive and unique; 3–50 ASCII letters, digits, dots, underscores or hyphens. Passwords must contain 8–72 characters and fit BCrypt's 72-byte limit. Only password hashes are persisted.
- Product IDs are generated integers. A description is optional and defaults to an empty string. Price is a non-negative decimal with up to 12 integer digits and 2 fractional digits; no particular currency was specified. Creation time is server-generated in UTC with `Instant`, serialized as ISO 8601, equivalent in intent to the assessment's Date property.
- Server-rendered Thymeleaf fulfills the Java-based view-engine interpretation; the browser uses vanilla JavaScript for REST API integration.
- Search uses JPA Specifications and prepared parameters rather than string-concatenated SQL. No database entities or password hashes are directly exposed to API consumers.
- Read endpoints use bounded Caffeine caches (500 entries each, 2-minute expiry). Successful mutations invalidate product and search caches. The cache is per application instance.
- Java does not have JavaScript-style async/await keywords. The search endpoint returns a CompletableFuture from a bounded worker pool, with the JPA read transaction opened in the worker. JPA I/O remains blocking, but does not block the servlet request thread during the query. Writes are synchronous and transactional.
- H2 and automatic schema updates are appropriate for a self-contained local assessment. For a real production deployment, use a managed transactional database with versioned migrations and backups, HTTPS, secure cookies (`SESSION_COOKIE_SECURE=true`), login rate limiting, externalized secrets, monitoring, and a shared cache or distributed invalidation where multiple instances are required.
- This solution targets a local deployment. It does not include an external hosting subscription or a public repository.

## Repository history

The initial commit contains only framework setup, library dependencies and Maven Wrapper files. Later commits are grouped by authentication, product features, frontend, testing and documentation. Do not distribute private local database files or credentials; the `.gitignore` excludes these and build artifacts.
