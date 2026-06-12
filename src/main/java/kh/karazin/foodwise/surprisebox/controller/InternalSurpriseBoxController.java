package kh.karazin.foodwise.surprisebox.controller;

import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.service.SurpriseBoxService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    private final SurpriseBoxService surpriseBoxService;

    @GetMapping("/{boxId}")
    public InternalSurpriseBoxDto getSurpriseBox(@PathVariable UUID boxId) {
        return surpriseBoxService.getSurpriseBoxForInternal(boxId);
    }

    /**
     * Decrement stock for a surprise box (called by order service). Returns
     * 204 No Content per ADR 0010 — no envelope, no body.
     */
    @PostMapping("/{boxId}/decrement-stock")
    public ResponseEntity<Void> decrementStock(@PathVariable UUID boxId) {
        surpriseBoxService.decrementStock(boxId);
        return ResponseEntity.noContent().build();
    }
}
