package kh.karazin.foodwise.surprisebox.adapter.out.messaging;

import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.BoxReservedPayload;
import kh.karazin.foodwise.common.event.payload.ReservationExpiredPayload;
import kh.karazin.foodwise.common.event.payload.StockUpdatedPayload;
import kh.karazin.foodwise.common.outbox.OutboxPublisher;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxEventPublisher;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Messaging adapter implementing the {@link SurpriseBoxEventPublisher} outbound
 * port. Builds the fw-common event payloads from domain objects and writes them
 * to the transactional outbox. Events are keyed by the box id (partitioning)
 * with the reservation id as the outbox aggregate id.
 */
@Component
@RequiredArgsConstructor
class SurpriseBoxEventPublisherAdapter implements SurpriseBoxEventPublisher {

    private final OutboxPublisher outboxPublisher;

    @Override
    public void boxReserved(Reservation reservation, StoreId storeId, int previousStock, int newStock) {
        UUID boxId = reservation.boxId().value();
        UUID reservationId = reservation.id().value();
        UUID orderId = reservation.orderId().map(OrderId::value).orElse(null);

        outboxPublisher.saveEvent(
                EventTopics.SURPRISE_BOX_RESERVED,
                boxId.toString(),
                EventTopics.SURPRISE_BOX_RESERVED,
                new BoxReservedPayload(
                        reservationId,
                        boxId,
                        orderId,
                        reservation.profileId().value(),
                        1,
                        reservation.expiresAt()),
                reservationId);

        outboxPublisher.saveEvent(
                EventTopics.SURPRISE_BOX_STOCK_UPDATED,
                boxId.toString(),
                EventTopics.SURPRISE_BOX_STOCK_UPDATED,
                new StockUpdatedPayload(boxId, storeId.value(), newStock, previousStock),
                reservationId);
    }

    @Override
    public void reservationExpired(Reservation reservation) {
        UUID boxId = reservation.boxId().value();
        outboxPublisher.saveEvent(
                EventTopics.RESERVATION_EXPIRED,
                boxId.toString(),
                EventTopics.RESERVATION_EXPIRED,
                new ReservationExpiredPayload(
                        reservation.id().value(),
                        boxId,
                        reservation.orderId().map(OrderId::value).orElse(null),
                        reservation.profileId().value()),
                reservation.id().value());
    }
}
