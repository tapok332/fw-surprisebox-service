package kh.karazin.foodwise.surprisebox.adapter.in.scheduler;

import kh.karazin.foodwise.surprisebox.application.port.in.ReservationLifecycleUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Driving adapter that periodically triggers reservation expiry. The transaction
 * boundary lives in {@link ReservationLifecycleUseCase#expireOverdueReservations()}.
 */
@Component
@RequiredArgsConstructor
public class ReservationExpirationScheduler {

    private final ReservationLifecycleUseCase reservationLifecycleUseCase;

    @Scheduled(fixedDelay = 30_000)
    public void expireReservations() {
        reservationLifecycleUseCase.expireOverdueReservations();
    }
}
