# order-service

Order processing & invoicing for the ACME Order Platform.
Calls **customer-service** (validate/fetch customer) and **notification-service** (order confirmation) over REST.

- **Port:** 8082  **Schema:** `order_db`  **Stack:** Spring Boot 3.2.5 / Java 21 / MySQL 8
- **API (v1):** `POST /api/v1/orders`, `GET /{id}`, `GET /{id}/invoice`, `GET /customer/{customerId}`, `PATCH /{id}/status`

## Config
`CUSTOMER_SERVICE_URL` (default http://localhost:8081), `NOTIFICATION_SERVICE_URL` (default http://localhost:8083)

## Run
```bash
mvn spring-boot:run
```
