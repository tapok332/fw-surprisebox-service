package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Internal API for inter-service communication (not exposed via gateway).
 *
 * <p>Returns typed {@link InternalSurpriseBoxDto} per ADR 0010 — no
 * {@code ApiResponse} envelope, no public-DTO leak ({@code pickup},
 * {@code description}, {@code retailPrice}, {@code rating}, {@code category}
 * are intentionally absent).
 */
@RestController
@RequestMapping("/internal/surprise-boxes")
@RequiredArgsConstructor
public class InternalSurpriseBoxController {

    private final SurpriseBoxUseCase surpriseBoxUseCase;

    @GetMapping("/{boxId}")
    public InternalSurpriseBoxDto getSurpriseBox(@PathVariable UUID boxId) {
        return SurpriseBoxRestMapper.toInternalDto(surpriseBoxUseCase.getById(new SurpriseBoxId(boxId)));
    }

    /**
     * Decrement stock for a surprise box (called by order service). Returns
     * 204 No Content per ADR 0010 — no envelope, no body.
     */
    @PostMapping("/{boxId}/decrement-stock")
    public ResponseEntity<Void> decrementStock(@PathVariable UUID boxId) {
        surpriseBoxUseCase.decrementStock(new SurpriseBoxId(boxId));
        return ResponseEntity.noContent().build();
    }
}
