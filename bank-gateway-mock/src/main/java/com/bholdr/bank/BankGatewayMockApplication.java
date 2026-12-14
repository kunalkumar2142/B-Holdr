package com.bholdr.bank;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BankGatewayMockApplication {
    public static void main(String[] args) {
        SpringApplication.run(BankGatewayMockApplication.class, args);
    }
}