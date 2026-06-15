package kh.karazin.foodwise.surprisebox.adapter.out.persistence;

import jakarta.persistence.*;
import kh.karazin.foodwise.surprisebox.domain.ReservationStatus;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA mapping of the {@code surprise_box_reservations} table. Pure persistence
 * model — behavior lives in the {@code domain.Reservation} aggregate. The status
 * column references the domain enum directly via {@code @Enumerated(STRING)}.
 */
@Entity
@Table(name = "surprise_box_reservations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurpriseBoxReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "box_id", nullable = false)
    private SurpriseBoxEntity box;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    /** Null for standalone reservations; set for order-driven ones (ADR 0015). */
    @Column(name = "order_id")
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ReservationStatus status = ReservationStatus.ACTIVE;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
