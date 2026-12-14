# B-Holdr - Digital Payment Wallet System

## Architecture Overview

The system consists of 6 microservices orchestrating a digital payment wallet using the **Saga pattern** for distributed transactions:

```
┌─────────────────┐      ┌────────────────────┐      ┌─────────────────┐
│   wallet-service│      │   transfer-service │      │   risk-service  │
│   (ledger, holds)│◄──►│   (saga orchestrator)│◄──►│ (velocity, fraud)│
└─────────────────┘      └────────────────────┘      └─────────────────┘
           │                   │                     │
           │                   │                     │
           ▼                   ▼                     ▼
┌─────────────────┐      ┌────────────────────┐      ┌─────────────────┐
│ notification-   │      │ bank-gateway-mock  │      │   shared-events │
│   service       │      │   (callbacks)      │      │   (DTOs)        │
└─────────────────┘      └────────────────────┘      └─────────────────┘
```

## Services

### 1. wallet-service (Port 8081)
- Manages wallets, balances, and double-entry ledger
- Exposes: `POST /api/wallets`, `GET /api/wallets/{id}/balance`, `GET /api/wallets/{id}/ledger`
- Enforces: balances never go negative, optimistic locking with @Version
- Maintains: wallet, ledger_entry, hold, processed_message tables

### 2. transfer-service (Port 8082)
- Saga orchestrator that coordinates multi-step transfers
- Exposes: `POST /api/transfers`, `GET /api/transfers/{id}`
- Drives state machine: PENDING → FUNDS_HELD → RISK_APPROVED → CREDITED → COMPLETED
- Handles compensations, timeouts, and recovery on startup
- Maintains: transfer, saga_instance, outbox_event, processed_message tables

### 3. risk-service (Port 8083)
- Checks velocity limits and fraud rules
- Returns APPROVE/REJECT with reason

### 4. notification-service (Port 8084)
- Consumes completion and failure events
- Idempotent notification logging

### 5. bank-gateway-mock (Port 8085)
- Simulates external bank/UPI provider
- Supports: success, failure, delayed, and duplicate callbacks
- Test endpoints: `/mock/bank/test/status/{status}`, `/mock/bank/test/clear`

### 6. shared-events Module
- Event and command DTOs for inter-service communication
- PlaceHoldCommand, PlaceHoldReply, CreditWalletCommand, CreditWalletReply, ReleaseHoldCommand, ReleaseHoldReply, RiskCheckCommand

## Saga State Machine

### Success Path:
```
PENDING → FUNDS_HELD → RISK_APPROVED → CREDITED → COMPLETED
```

### Failure Path:
```
PENDING/FUNDS_HELD/RISK_APPROVED → COMPENSATING → FAILED
```

### Transitions Allowed:
- PENDING → FUNDS_HELD (place hold)
- PENDING → COMPENSATING (risk rejected)
- FUNDS_HELD → RISK_APPROVED (risk approved)
- FUNDS_HELD → COMPENSATING (hold failed)
- RISK_APPROVED → CREDITED (place hold captured)
- RISK_APPROVED → COMPENSATING (risk reversed)
- CREDITED → COMPLETED (transfer complete)
- COMPENSATING → FAILED (compensation done)

## Saga Steps (Orchestrated)

1. **Create transfer** as PENDING with idempotency_key (unique constraint)
2. **Risk approval**: Send RiskCheckCommand via Kafka
   - On REJECT: go to compensation
3. **Place hold**: Send PlaceHoldCommand via Kafka
   - On insufficient funds: compensate
4. **Credit receiver**: Send CreditWalletCommand via Kafka
   - On failure: release hold (compensation) and fail transfer
5. **Mark COMPLETED**: Publish TransferCompleted through outbox

## Compensations

- **Release hold**: Returns held funds to sender
- Idempotent (safe to run twice)
- Retried with exponential backoff
- STUCK state raised for manual review if retries fail

## Transactional Outbox

- Every event written to outbox_event in same local transaction as state change
- Relay polls unpublished rows, publishes to Kafka, marks published
- Consumers must tolerate duplicates (idempotent via processed_message)

## Concurrency Control

- **Optimistic locking**: @Version on wallet and transfer rows
- **Retry on conflict**: spring-retry annotation
- **Deadlock prevention**: Always acquire locks in ascending wallet ID order
- **Pessimistic locking**: SELECT FOR UPDATE for critical operations

## Idempotency

- **Client-facing**: POST /transfers requires Idempotency-Key header
- **Consumer-side**: Record message_id in processed_message within same transaction
- Duplicate requests return original transfer

## Rate Limiting (pending - not implemented yet)

- PIN/OTP attempts and transfer requests per user with Redis and Bucket4j
- To be enabled later per user instructions

## Testing

### Unit Tests:
- State machine transitions
- Ledger balancing
- Money arithmetic (no double precision errors)

### Integration Tests (Testcontainers):
- Full saga success path
- Risk rejection path
- Insufficient funds path
- Failure at credit step with compensation
- Duplicate requests with same idempotency key
- Duplicate Kafka messages
- Concurrency: many concurrent transfers from one wallet
- Failure: kill transfer-service mid-saga, restart, verify completion

## Docker Compose

Run the full stack:
```bash
docker-compose up -d
```

Services accessible at:
- wallet-service: http://localhost:8081
- transfer-service: http://localhost:8082
- risk-service: http://localhost:8083
- notification-service: http://localhost:8084
- bank-gateway-mock: http://localhost:8085

## Sequence Diagrams

### Success Saga Sequence:
```mermaid
sequenceDiagram
    participant Client
    participant Transfer-Service as Orchestrator
    participant Risk-Service
    participant Wallet-Service
    participant Kafka
    
    Client->>Transfer-Service: POST /transfers (Idempotency-Key)
    Transfer-Service->>Kafka: RiskCheckCommand
    Risk-Service->>Risk-Service: APPROVE
    Risk-Service->>Kafka: RiskCheckReply(APPROVE)
    Transfer-Service->>Kafka: PlaceHoldCommand
    Wallet-Service->>Wallet-Service: Place hold
    Wallet-Service->>Kafka: PlaceHoldReply(SUCCESS)
    Transfer-Service->>Kafka: CreditWalletCommand
    Wallet-Service->>Wallet-Service: Credit wallet, capture hold
    Wallet-Service->>Kafka: CreditWalletReply(SUCCESS)
    Transfer-Service->>Kafka: TransferCompleted
    Client->>Transfer-Service: GET /transfers/{id} (COMPLETED)
```

### Failure Saga Sequence (Risk Rejection):
```mermaid
sequenceDiagram
    participant Client
    participant Transfer-Service as Orchestrator
    participant Risk-Service
    
    Client->>Transfer-Service: POST /transfers (Idempotency-Key)
    Transfer-Service->>Kafka: RiskCheckCommand
    Risk-Service->>Risk-Service: REJECT
    Risk-Service->>Kafka: RiskCheckReply(REJECT, "Daily limit exceeded")
    Transfer-Service->>Transfer-Service: COMPENSATING
    Transfer-Service->>Kafka: ReleaseHoldCommand
    Wallet-Service->>Wallet-Service: Release hold (idempotent)
    Transfer-Service->>Client: GET /transfers/{id} (FAILED)
```

## Error Codes

- `INSUFFICIENT_FUNDS` - Wallet balance too low for hold
- `LIMIT_EXCEEDED` - Daily velocity limit surpassed
- `DUPLICATE_REQUEST` - Same idempotency key used
- `INVALID_STATE` - Invalid saga transition attempted
- `INTERNAL_ERROR` - Unexpected system error