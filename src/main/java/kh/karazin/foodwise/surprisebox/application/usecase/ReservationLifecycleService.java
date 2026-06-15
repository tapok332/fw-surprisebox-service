package kh.karazin.foodwise.surprisebox.application.usecase;

import kh.karazin.foodwise.surprisebox.application.port.in.ReservationLifecycleUseCase;
import kh.karazin.foodwise.surprisebox.application.port.out.ReservationRepository;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxEventPublisher;
import kh.karazin.foodwise.surprisebox.application.port.out.SurpriseBoxRepository;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Reservation lifecycle transitions driven by the scheduler (expiry) and by
 * inbound order events (completion / cancellation).
 *
 * <p>The "active reservations for a profile" lookups deliberately reuse the
 * {@code findActiveExpiringBefore(now + 1 day)} query from the pre-hexagonal
 * service so behaviour stays byte-identical.
 */
@Slf4j
@Service
@RequiredArgsConstructor
class ReservationLifecycleService implements ReservationLifecycleUseCase {

    private static final long PROFILE_LOOKAHEAD_SECONDS = 86_400;

    private final ReservationRepository reservationRepository;
    private final SurpriseBoxRepository boxRepository;
    private final SurpriseBoxEventPublisher eventPublisher;

    @Override
    @Transactional
    public void expireOverdueReservations() {
        List<Reservation> expired = reservationRepository.findActiveExpiringBefore(Instant.now());

        for (Reservation reservation : expired) {
            reservation.expire();
            reservationRepository.save(reservation);

            SurpriseBox box = boxRepository.findById(reservation.boxId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Box missing for reservation: " + reservation.id().value()));
            box.restoreStock(1);
            boxRepository.save(box);

            eventPublisher.reservationExpired(reservation);

            log.info("Expired reservation {} for box {}",
                    reservation.id().value(), reservation.boxId().value());
        }

        if (!expired.isEmpty()) {
            log.info("Expired {} reservations", expired.size());
        }
    }

    @Override
    @Transactional
    public void completeReservationsForProfile(ProfileId profileId) {
        activeReservationsForProfile(profileId).forEach(reservation -> {
            reservation.complete();
            reservationRepository.save(reservation);
            log.info("Marked reservation {} as COMPLETED", reservation.id().value());
        });
    }

    @Override
    @Transactional
    public void cancelReservationsForOrder(OrderId orderId) {
        for (Reservation reservation : reservationRepository.findByOrderId(orderId)) {
            // Restore stock only when the reservation still holds it. An already
            // EXPIRED reservation (scheduler beat us) — or a redelivered cancel —
            // has already released its unit, so skipping keeps stock single-sourced.
            if (!reservation.holdsStock()) {
                log.debug("Reservation {} already released stock ({}), skipping cancel",
                        reservation.id().value(), reservation.status());
                continue;
            }

            SurpriseBox box = boxRepository.findById(reservation.boxId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Box missing for reservation: " + reservation.id().value()));
            box.restoreStock(1);
            boxRepository.save(box);

            reservation.cancel();
            reservationRepository.save(reservation);

            log.info("Cancelled reservation {} and restored stock for box {} (order {})",
                    reservation.id().value(), reservation.boxId().value(), orderId.value());
        }
    }

    private List<Reservation> activeReservationsForProfile(ProfileId profileId) {
        return reservationRepository
                .findActiveExpiringBefore(Instant.now().plusSeconds(PROFILE_LOOKAHEAD_SECONDS))
                .stream()
                .filter(reservation -> reservation.belongsTo(profileId))
                .toList();
    }
}
