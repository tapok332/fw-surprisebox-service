package kh.karazin.foodwise.surprisebox.service;

import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.ReservationExpiredPayload;
import kh.karazin.foodwise.common.outbox.OutboxPublisher;
import kh.karazin.foodwise.surprisebox.entity.ReservationStatus;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Scheduled job that expires ACTIVE reservations past their deadline,
 * restores stock, and publishes reservation.expired events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpirationJob {

    private final SurpriseBoxReservationRepository reservationRepository;
    private final SurpriseBoxRepository boxRepository;
    private final OutboxPublisher outboxPublisher;

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void expireReservations() {
        var expired = reservationRepository.findByStatusAndExpiresAtBefore(
                ReservationStatus.ACTIVE, Instant.now());

        for (var reservation : expired) {
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);

            // Restore stock
            var box = reservation.getBox();
            box.setStock(box.getStock() + 1);
            boxRepository.save(box);

            // Publish reservation.expired event
            outboxPublisher.saveEvent(
                    EventTopics.RESERVATION_EXPIRED,
                    reservation.getBox().getId().toString(),
                    EventTopics.RESERVATION_EXPIRED,
                    new ReservationExpiredPayload(
                            reservation.getId(),
                            reservation.getBox().getId(),
                            null,
                            reservation.getProfileId()
                    ),
                    reservation.getId()
            );

            log.info("Expired reservation {} for box {}", reservation.getId(), box.getId());
        }

        if (!expired.isEmpty()) {
            log.info("Expired {} reservations", expired.size());
        }
    }
}
