package com.bholdr.notification.controller;

import com.bholdr.notification.entity.Notification;
import com.bholdr.notification.repository.NotificationRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository notificationRepository;

    @PostMapping
    public ResponseEntity<String> sendNotification(@Valid @RequestBody NotificationRequest request) {
        Notification notification = new Notification();
        notification.setId(UUID.randomUUID());
        notification.setEventType(request.eventType());
        notification.setTransferId(request.transferId());
        notification.setStatus("SENT");
        notification.setPayload(request.payload());
        notificationRepository.save(notification);

        log.info("Notification sent: type={}, transferId={}", request.eventType(), request.transferId());
        return ResponseEntity.ok("Notification sent");
    }

    @GetMapping("/{id}")
    public ResponseEntity<Notification> getNotification(@PathVariable UUID id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found"));
        return ResponseEntity.ok(notification);
    }

    @KafkaListener(topics = "transfer-completed-topic, transfer-failed-topic")
    public void handleSagaEvents(String payload) {
        log.info("Received saga event: {}", payload);
        Notification notification = new Notification();
        notification.setId(UUID.randomUUID());
        notification.setEventType("saga_event");
        notification.setPayload(payload);
        notification.setStatus("PROCESSED");
        notificationRepository.save(notification);
        log.info("Saga event processed and logged");
    }

    public record NotificationRequest(String eventType, UUID transferId, String payload) {}
}