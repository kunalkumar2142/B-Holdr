package com.bholdr.bank.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bank_gateway_callback")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BankGatewayCallback {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "callback_type", length = 50, nullable = false)
    private String callbackType;

    @Column(name = "status", length = 20, nullable = false)
    private String status;

    @Column(name = "transaction_id", length = 255, nullable = false)
    private String transactionId;

    @Column(name = "bank_reference", length = 255)
    private String bankReference;

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "processed", nullable = false)
    private boolean processed = false;
}