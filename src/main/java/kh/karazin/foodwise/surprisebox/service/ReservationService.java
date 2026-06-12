package kh.karazin.foodwise.surprisebox.service;

import kh.karazin.foodwise.surprisebox.entity.ReservationStatus;
import kh.karazin.foodwise.surprisebox.entity.SurpriseBoxReservationEntity;
import kh.karazin.foodwise.surprisebox.repository.SurpriseBoxReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Service for managing reservations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final SurpriseBoxReservationRepository reservationRepository;

    @Transactional
    public SurpriseBoxReservationEntity save(SurpriseBoxReservationEntity reservation) {
        return reservationRepository.save(reservation);
    }

    @Transactional(readOnly = true)
    public Optional<SurpriseBoxReservationEntity> findByBoxAndProfile(UUID boxId, UUID profileId, ReservationStatus status) {
        return reservationRepository.findByBoxIdAndProfileIdAndStatus(boxId, profileId, status);
    }

    @Transactional(readOnly = true)
    public Optional<SurpriseBoxReservationEntity> findById(UUID id) {
        return reservationRepository.findById(id);
    }
}
