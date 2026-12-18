package com.bholdr.bank.repository;

import com.bholdr.bank.entity.BankGatewayCallback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BankGatewayCallbackRepository extends JpaRepository<BankGatewayCallback, UUID> {
}