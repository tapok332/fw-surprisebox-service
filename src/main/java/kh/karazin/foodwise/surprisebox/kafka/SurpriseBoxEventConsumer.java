package kh.karazin.foodwise.surprisebox.kafka;

import kh.karazin.foodwise.common.event.DomainEvent;
import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.OrderCancelledPayload;
import kh.karazin.foodwise.common.event.payload.OrderCompletedPayload;
import kh.karazin.foodwise.common.idempotency.IdempotentConsumer;
import kh.karazin.foodwise.surprisebox.entity.ReservationStatus;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.UUID;

/**
 * Kafka consumer for order events affecting surprise box reservations.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SurpriseBoxEventConsumer {

    private final SurpriseBoxReservationRepository reservationRepository;
    private final SurpriseBoxRepository boxRepository;
    private final IdempotentConsumer idempotentConsumer;
    private final JsonMapper objectMapper;

    /**
     * Handle order.completed: mark reservation as COMPLETED.
     *
     * <p>Acknowledges only on success. On failure the exception bubbles to
     * the shared {@link kh.karazin.foodwise.common.kafka.KafkaErrorHandlerConfig}
     * error handler, which retries with exponential backoff and ultimately
     * routes the record to {@code order.completed.DLT}.
     */
    @KafkaListener(topics = EventTopics.ORDER_COMPLETED, groupId = "surprisebox-service",
            containerFactory = "kafkaListenerContainerFactory")
    @Transactional
    public void handleOrderCompleted(@Payload DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            var payload = objectMapper.convertValue(event.payload(), OrderCompletedPayload.class);
            log.info("Processing order.completed for order {}", payload.orderId());

            // Find active reservations for this profile and mark as completed
            // In real scenario, the order would contain reservation ID; here we use profile
            var reservations = reservationRepository.findByStatusAndExpiresAtBefore(
                    ReservationStatus.ACTIVE, java.time.Instant.now().plusSeconds(86400));
            reservations.stream()
                    .filter(r -> r.getProfileId().equals(payload.profileId()))
                    .forEach(r -> {
                        r.setStatus(ReservationStatus.COMPLETED);
                        reservationRepository.save(r);
                        log.info("Marked reservation {} as COMPLETED", r.getId());
                    });
        });
        ack.acknowledge();
    }

    /**
     * Handle order.cancelled: restore stock and cancel reservation.
     *
     * <p>Ack semantics identical to {@link #handleOrderCompleted}: success
     * acks, failure rethrows to {@code KafkaErrorHandlerConfig} → retry → DLT.
     */
    @KafkaListener(topics = EventTopics.ORDER_CANCELLED, groupId = "surprisebox-service",
            containerFactory = "kafkaListenerContainerFactory")
    @Transactional
    public void handleOrderCancelled(@Payload DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            var payload = objectMapper.convertValue(event.payload(), OrderCancelledPayload.class);
            log.info("Processing order.cancelled for order {}", payload.orderId());

            // Restore stock for each cancelled surprise box item
            if (payload.items() != null) {
                for (var item : payload.items()) {
                    boxRepository.findById(item.surpriseBoxId()).ifPresent(box -> {
                        box.setStock(box.getStock() + item.quantity());
                        boxRepository.save(box);
                        log.info("Restored {} stock for box {}", item.quantity(), box.getId());
                    });
                }
            }

            // Cancel active reservations for this profile
            var reservations = reservationRepository.findByStatusAndExpiresAtBefore(
                    ReservationStatus.ACTIVE, java.time.Instant.now().plusSeconds(86400));
            reservations.stream()
                    .filter(r -> r.getProfileId().equals(payload.profileId()))
                    .forEach(r -> {
                        r.setStatus(ReservationStatus.CANCELLED);
                        reservationRepository.save(r);
                        log.info("Cancelled reservation {}", r.getId());
                    });
        });
        ack.acknowledge();
    }
}
