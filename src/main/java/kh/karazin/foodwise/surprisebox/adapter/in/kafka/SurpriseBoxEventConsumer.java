package kh.karazin.foodwise.surprisebox.adapter.in.kafka;

import kh.karazin.foodwise.common.event.DomainEvent;
import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.OrderCancelledPayload;
import kh.karazin.foodwise.common.event.payload.OrderCompletedPayload;
import kh.karazin.foodwise.common.idempotency.IdempotentConsumer;
import kh.karazin.foodwise.surprisebox.application.port.in.CancelledBoxItem;
import kh.karazin.foodwise.surprisebox.application.port.in.ReservationLifecycleUseCase;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * Kafka consumer for order events affecting surprise box reservations. Driving
 * adapter — it translates events into use-case calls and never touches
 * persistence directly.
 *
 * <p>{@code @Transactional} on the listener keeps the idempotency marker and the
 * business operation in one transaction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SurpriseBoxEventConsumer {

    private final ReservationLifecycleUseCase reservationLifecycleUseCase;
    private final IdempotentConsumer idempotentConsumer;
    private final JsonMapper objectMapper;

    /**
     * Handle order.completed: mark the profile's reservations COMPLETED.
     *
     * <p>Acknowledges only on success. On failure the exception bubbles to the
     * shared {@link kh.karazin.foodwise.common.kafka.KafkaErrorHandlerConfig}
     * error handler, which retries with exponential backoff and ultimately routes
     * the record to {@code order.completed.DLT}.
     */
    @KafkaListener(topics = EventTopics.ORDER_COMPLETED, groupId = "surprisebox-service",
            containerFactory = "kafkaListenerContainerFactory")
    @Transactional
    public void handleOrderCompleted(@Payload DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            var payload = objectMapper.convertValue(event.payload(), OrderCompletedPayload.class);
            log.info("Processing order.completed for order {}", payload.orderId());
            reservationLifecycleUseCase.completeReservationsForProfile(new ProfileId(payload.profileId()));
        });
        ack.acknowledge();
    }

    /**
     * Handle order.cancelled: restore stock and cancel the profile's reservations.
     *
     * <p>Ack semantics identical to {@link #handleOrderCompleted}: success acks,
     * failure rethrows to {@code KafkaErrorHandlerConfig} → retry → DLT.
     */
    @KafkaListener(topics = EventTopics.ORDER_CANCELLED, groupId = "surprisebox-service",
            containerFactory = "kafkaListenerContainerFactory")
    @Transactional
    public void handleOrderCancelled(@Payload DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            var payload = objectMapper.convertValue(event.payload(), OrderCancelledPayload.class);
            log.info("Processing order.cancelled for order {}", payload.orderId());
            List<CancelledBoxItem> items = payload.items() == null ? List.of()
                    : payload.items().stream()
                            .map(item -> new CancelledBoxItem(
                                    new SurpriseBoxId(item.surpriseBoxId()), item.quantity()))
                            .toList();
            reservationLifecycleUseCase.restoreStockAndCancelReservations(
                    items, new ProfileId(payload.profileId()));
        });
        ack.acknowledge();
    }
}
