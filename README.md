# Order Management API

A lightweight Order Management REST API built with Java 21 and Spring Boot. Its structure follows
the conventions of the [Ensono Stacks Java](https://github.com/amido/stacks-java) Simple API.

The API lets you:

1. Create an order
2. Retrieve an order by ID
3. Retrieve all orders for a customer
4. Cancel an order
5. Calculate order totals (line totals and order totals are calculated on creation)

## Technology stack

| Concern         | Technology                                        |
|-----------------|---------------------------------------------------|
| Language        | Java 21                                           |
| Framework       | Spring Boot 4.2 (Spring Web MVC, Spring Data JPA) |
| Build           | Maven (Maven Wrapper included)                    |
| Database        | H2 in-memory database                             |
| Validation      | Jakarta Bean Validation (Hibernate Validator)     |
| Mapping         | MapStruct                                         |
| Boilerplate     | Lombok                                            |
| Testing         | JUnit 5, Mockito, AssertJ, Spring MockMvc         |
| Error responses | RFC 9457 Problem Details (`application/problem+json`) |
| Containers      | Docker / Docker Compose                           |

## Architecture

The application uses a conventional layered architecture:

```text
OrderController   (api.v1)           REST endpoints, request validation, HTTP status codes
      |
OrderService      (service.v1)       Business logic and transactions
      |                              uses OrderTotalCalculator (service.utility) and OrderMapper (mappers)
OrderRepository   (repository)       Spring Data JPA repository
      |
H2 database
```

- API DTOs (`api.v1.dto.request` / `api.v1.dto.response`) are kept separate from the JPA
  entities (`domain`). MapStruct converts entities into response DTOs.
- Dependencies are injected through constructors (Lombok `@RequiredArgsConstructor`).
- All monetary values use `BigDecimal` with a scale of 2.
- `GlobalExceptionHandler` converts exceptions into Problem Details responses.

### Project structure

```text
src/main/java/com/ensono/stacks/workloads
├── Application.java
├── ApplicationConfig.java                  # Clock bean (makes timestamps testable)
├── api
│   └── GlobalExceptionHandler.java
└── order
    ├── api/v1
    │   ├── OrderController.java
    │   └── dto
    │       ├── request                     # CreateOrderRequest, CreateOrderItemRequest
    │       └── response                    # OrderDTO, OrderItemDTO, ResourceCreatedResponse
    ├── domain                              # Order, OrderItem (JPA entities), OrderStatus
    ├── exception                           # OrderNotFoundException, InvalidOrderStateException
    ├── mappers                             # OrderMapper (MapStruct)
    ├── repository                          # OrderRepository
    └── service
        ├── utility                         # OrderTotalCalculator
        └── v1                              # OrderService
```

## Prerequisites

You can build and run the application in one of two ways:

- **Docker (recommended, no local Java needed):** Docker Desktop or Docker Engine with
  Docker Compose v2.
- **Local:** JDK 21. You don't need to install Maven because the Maven Wrapper (`mvnw`)
  downloads it.

## Build

### With Docker

The multi-stage [Dockerfile](Dockerfile) compiles the code, runs the full test suite, and packages
the application into a small JRE image. The image build fails if any test fails.

```bash
docker compose build
```

### Locally

```bash
./mvnw clean verify          # macOS / Linux
mvnw.cmd clean verify        # Windows
```

The executable jar is written to `target/ensono-java-pr-review-assessment-1.0.0-SNAPSHOT.jar`.

## Run

### With Docker

```bash
docker compose up --build
```

To stop the application:

```bash
docker compose down
```

### Locally

```bash
./mvnw spring-boot:run
# or
java -jar target/ensono-java-pr-review-assessment-1.0.0-SNAPSHOT.jar
```

The API listens on `http://localhost:8080`. To check that it's running:

```bash
curl http://localhost:8080/actuator/health
```

The database is in-memory, so all data is lost when the application stops.

## API endpoints

| Method | Path                                | Description                      | Success | Errors        |
|--------|-------------------------------------|----------------------------------|---------|---------------|
| POST   | `/v1/orders`                        | Create an order                  | 201     | 400           |
| GET    | `/v1/orders/{orderId}`              | Get an order by ID               | 200     | 400, 404      |
| GET    | `/v1/orders?customerId={customerId}`| Get a customer's orders, newest first | 200 | 400        |
| POST   | `/v1/orders/{orderId}/cancel`       | Cancel an order                  | 200     | 400, 404, 409 |
| GET    | `/actuator/health`                  | Health check                     | 200     |               |

### Order model

| Field                | Type              | Notes                                             |
|----------------------|-------------------|---------------------------------------------------|
| `id`                 | UUID              | Generated by the server                           |
| `customerId`         | UUID              | Required                                          |
| `items`              | array             | 1 to 100 items                                    |
| `items[].productId`  | string            | Required, not blank, at most 64 characters        |
| `items[].quantity`   | integer           | Required, 1 to 1000                               |
| `items[].unitPrice`  | decimal           | Required, at least 0.01, at most 2 decimal places and 8 integer digits |
| `items[].totalPrice` | decimal           | Calculated as `unitPrice × quantity`              |
| `totalPrice`         | decimal           | Calculated as the sum of the item totals          |
| `status`             | `CREATED` or `CANCELLED` | New orders start as `CREATED`              |
| `createdAt`          | ISO-8601 instant  | Set by the server (UTC)                           |

You can only cancel an order whose status is `CREATED`. If you cancel an order that is already
cancelled, the API returns `409 Conflict`.

## Example requests

### Create an order

```bash
curl -i -X POST http://localhost:8080/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
        "customerId": "6f1c7a3e-0a6b-4f7e-9d3e-2b1f0c9a8e71",
        "items": [
          { "productId": "SKU-1", "quantity": 3, "unitPrice": 9.99 },
          { "productId": "SKU-2", "quantity": 2, "unitPrice": 0.10 }
        ]
      }'
```

Response: `201 Created`, with a `Location: http://localhost:8080/v1/orders/{id}` header

```json
{ "id": "bcbbe89d-bfb6-45a0-a1f4-0c7cca17cabb" }
```

### Get an order

```bash
curl http://localhost:8080/v1/orders/bcbbe89d-bfb6-45a0-a1f4-0c7cca17cabb
```

```json
{
  "id": "bcbbe89d-bfb6-45a0-a1f4-0c7cca17cabb",
  "customerId": "6f1c7a3e-0a6b-4f7e-9d3e-2b1f0c9a8e71",
  "items": [
    { "productId": "SKU-1", "quantity": 3, "unitPrice": 9.99, "totalPrice": 29.97 },
    { "productId": "SKU-2", "quantity": 2, "unitPrice": 0.10, "totalPrice": 0.20 }
  ],
  "totalPrice": 30.17,
  "status": "CREATED",
  "createdAt": "2026-12-18T16:28:21.689301Z"
}
```

### Get a customer's orders

```bash
curl "http://localhost:8080/v1/orders?customerId=6f1c7a3e-0a6b-4f7e-9d3e-2b1f0c9a8e71"
```

The response is a JSON array of orders, newest first. If the customer has no orders, the array is
empty.

### Cancel an order

```bash
curl -X POST http://localhost:8080/v1/orders/bcbbe89d-bfb6-45a0-a1f4-0c7cca17cabb/cancel
```

The response is the updated order with `"status": "CANCELLED"`.

### Error responses

Errors use the RFC 9457 Problem Details format. Validation failures also list each invalid field:

```json
{
  "title": "Invalid request",
  "status": 400,
  "detail": "Request validation failed",
  "errors": [
    { "field": "items[0].quantity", "message": "must be greater than or equal to 1" },
    { "field": "items[0].unitPrice", "message": "must be greater than or equal to 0.01" }
  ]
}
```

```json
{ "title": "Order not found", "status": 404, "detail": "Order with id '...' was not found" }
```

## Testing

Each test is tagged with JUnit 5 `@Tag("Unit")` or `@Tag("Integration")`.

| Test class                  | Type        | Covers                                                        |
|-----------------------------|-------------|---------------------------------------------------------------|
| `OrderTotalCalculatorTest`  | Unit        | Line and order totals, `BigDecimal` precision, invalid inputs |
| `OrderTest`                 | Unit        | Domain rules, including cancellation state transitions        |
| `OrderServiceTest`          | Unit        | Service logic with a mocked repository (Mockito)              |
| `OrderControllerTest`       | Unit        | `@WebMvcTest`: status codes, validation (quantities, prices), error responses |
| `OrderIntegrationTest`      | Integration | Full Spring context with H2: create, retrieve, cancel, 404, 400, health |

### Run the tests with Docker (no local Java needed)

```bash
# macOS / Linux
docker run --rm -v "$PWD":/workspace -v ensono-m2:/root/.m2 -w /workspace \
  maven:3.9-eclipse-temurin-21 mvn -B verify

# Windows PowerShell
docker run --rm -v "${PWD}:/workspace" -v ensono-m2:/root/.m2 -w /workspace `
  maven:3.9-eclipse-temurin-21 mvn -B verify
```

The `ensono-m2` volume caches Maven dependencies between runs. `docker compose build` also runs
the full test suite.

### Run the tests locally

```bash
./mvnw test                          # all tests
./mvnw test -Dgroups=Unit            # unit tests only
./mvnw test -Dgroups=Integration     # integration tests only
```
