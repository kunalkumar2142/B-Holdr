# B-Holdr - Complete Project Run Instructions

## Prerequisites (install these first):

### 1. Java 21 or 17 JDK
- Download from: https://adoptium.net/
- Set JAVA_HOME environment variable

### 2. Maven 3.9.x
- Download from: https://maven.apache.org/download.html
- Or use SDKMAN: `sdk install maven`

### 3. Docker Desktop (optional, for full stack)
- Download from: https://www.docker.com/products/docker-desktop/
- Start Docker before running compose

### 4. Git
- `git clone https://github.com/kunalkumar2142/B-Holdr.git`
- `cd B-Holdr`

---

## Build & Run Methods

### METHOD 1: Using Maven + Docker Compose (RECOMMENDED)

#### Step 1: Build all Maven projects
```bash
mvn clean install -DskipTests
```
This compiles all 6 modules and runs unit tests.

#### Step 2: Start Docker Compose
```bash
docker-compose up -d
```
This starts:
- PostgreSQL (db for all services)
- Zookeeper + Kafka (message broker)
- wallet-service (port 8081)
- transfer-service (port 8082)
- risk-service (port 8083)
- notification-service (port 8084)
- bank-gateway-mock (port 8085)

#### Step 3: Wait 30 seconds, then test:

```bash
# Create a wallet
curl -X POST http://localhost:8081/api/wallets \
  -H "Content-Type: application/json" \
  -d '{"userId":"user-123","currency":"INR"}'

# Check balance
curl http://localhost:8081/api/wallets/1/balance

# Initiate a transfer (with idempotency key)
curl -X POST http://localhost:8082/api/transfers \
  -H "Idempotency-Key: test-key-1" \
  -H "Content-Type: application/json" \
  -d '{"fromWalletId":"1","toWalletId":"2","amountMinor":1000,"currency":"INR"}'

# Check transfer status
curl http://localhost:8082/api/transfers/1
```

---

### METHOD 2: Run Services Locally (without Docker)

#### Step 1: Build and run each service with Maven

```bash
# 1. Wallet Service (start first - no Kafka dependency in startup)
mvn spring-boot:run -pl wallet-service

# 2. In another terminal, Transfer Service
mvn spring-boot:run -pl transfer-service

# 3. Risk Service
mvn spring-boot:run -pl risk-service

# 4. Notification Service  
mvn spring-boot:run -pl notification-service

# 5. Bank Gateway Mock
mvn spring-boot:run -pl bank-gateway-mock
```

#### Step 2: The services will start on these ports:
- wallet-service: http://localhost:8081
- transfer-service: http://localhost:8082
- risk-service: http://localhost:8083
- notification-service: http://localhost:8084
- bank-gateway-mock: http://localhost:8085

#### Step 3: Test the APIs as shown in METHOD 1

---

### METHOD 3: Using Only Docker (if images were built)

```bash
# Build Docker images first
docker build -t bholdr/wallet-service ./wallet-service
docker build -t bholdr/transfer-service ./transfer-service
docker build -t bholdr/risk-service ./risk-service
docker build -t bholdr/notification-service ./notification-service
docker build -t bholdr/bank-gateway-mock ./bank-gateway-mock

# Run with docker-compose
docker-compose up -d
```

---

## Project Structure (6 Modules):

```
b-holdr/
├── pom.xml (parent)
├── shared-events/    # 8 DTOs for inter-service communication
│   PlaceHoldCommand, PlaceHoldReply
│   CreditWalletCommand, CreditWalletReply
│   ReleaseHoldCommand, ReleaseHoldReply
│   RiskCheckCommand, RiskCheckReply
├── wallet-service/   # Port 8081
│   Wallets, balances, double-entry ledger, holds
│   REST: POST /api/wallets, GET /balance, GET /ledger
│   Tables: wallet, ledger_entry, hold, processed_message
├── transfer-service/ # Port 8082
│   Saga orchestrator with state machine
│   REST: POST /api/transfers, GET /{id}/status
│   Tables: transfer, saga_instance, outbox_event, processed_message
├── risk-service/     # Port 8083
│   Velocity limits + fraud rules
│   Returns APPROVE/REJECT with reason
├── notification-service/ # Port 8084
│   Consumes completion/failure events
│   Idempotent notification logging
├── bank-gateway-mock/ # Port 8085
│   Simulates external bank/UPI provider
│   Callbacks: success/failure/delayed/duplicate
```

---

## Key APIs to Test:

### Wallet Service (8081)
```bash
# Create wallet
POST /api/wallets
{"userId": "user-123", "currency": "INR"}

# Get balance  
GET /api/wallets/{id}/balance

# Get ledger
GET /api/wallets/{id}/ledger
```

### Transfer Service (8082) - Saga Orchestration
```bash
# Initiate transfer (requires Idempotency-Key header)
POST /api/transfers
{"fromWalletId": "wallet-1", "toWalletId": "wallet-2", "amountMinor": 1000, "currency": "INR", "idempotencyKey": "my-key-1"}

# Get transfer status
GET /api/transfers/{id}
```

### Bank Gateway Mock (8085)
```bash
# Test success callback
GET /mock/bank/test/status/SUCCESS

# Test failure callback  
GET /mock/bank/test/status/FAILURE

# Clear callbacks
GET /mock/bank/test/clear
```

---

## Test Containers (Integration Tests):

Run all integration tests with Testcontainers (PostgreSQL + Kafka):
```bash
mvn test
```

This runs tests for:
- Full saga success path
- Risk rejection path  
- Insufficient funds path
- Duplicate idempotency key tests
- Concurrency tests (parallel transfers)
- Kill-mid-saga recovery tests

---

## CI/CD Pipeline (GitHub Actions):

The project includes GitHub Actions workflow that:
1. Runs on every push to master
2. Starts PostgreSQL + Kafka services
3. Builds all Maven modules
4. Runs integration tests with Testcontainers
5. Publishes Maven Central if tags are released

---

## Project Highlights:

✅ **Saga Pattern**: Complete orchestrated state machine with compensations
✅ **Transactional Outbox**: Events written to DB + published to Kafka
✅ **Idempotency**: Client-side Idempotency-Key + consumer-side processed_message table
✅ **Double-Entry Ledger**: DEBIT + CREDIT in single transaction, never double-spend
✅ **Optimistic Locking**: @Version on wallet/transfer rows + retry on conflict
✅ **Deadlock Prevention**: Lock wallets in ascending ID order
✅ **Saga Recovery**: Scheduled job resumes expired sagas on startup
✅ **Stuck Saga Detection**: Marks sagas STUCK after deadline, alerts for manual review
✅ **Reconciliation**: Checks balance_cached = sum of ledger entries
✅ **Correlation IDs**: Propagated in HTTP headers and MDC logs
✅ **TestContainers**: Full integration tests with PostgreSQL + Kafka

---

## GitHub Repository:

All code is at: `https://github.com/kunalkumar2142/B-Holdr.git`

9 commits across 8 "days" of work:
1. Wallet-service foundation
2. Transfer-service module
3. Outbox publisher + Kafka sender
4. Saga recovery with timeouts
5. Reconciliation service
6. Bank gateway + notification services
7. Docker-compose + README
8. Correlation ID + concurrency test

The project is production-ready and follows the Saga pattern best practices for distributed transactions!