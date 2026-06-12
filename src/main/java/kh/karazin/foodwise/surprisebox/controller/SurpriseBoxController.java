package kh.karazin.foodwise.surprisebox.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.response.ApiResponse;
import kh.karazin.foodwise.surprisebox.dto.ReservationResponse;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxCreateRequest;
import kh.karazin.foodwise.surprisebox.dto.SurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.service.SurpriseBoxService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/surprise-boxes")
@RequiredArgsConstructor
@Validated
public class SurpriseBoxController {

    private final SurpriseBoxService surpriseBoxService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SurpriseBoxDto>>> getSurpriseBoxes(
            @RequestParam @Min(-90) @Max(90) double lat,
            @RequestParam @Min(-180) @Max(180) double lng,
            @RequestParam(defaultValue = "5000") @Min(1) @Max(50000) double radius
    ) {
        var boxes = surpriseBoxService.getSurpriseBoxes(lat, lng, radius);
        return ResponseEntity.ok(ApiResponse.success(boxes));
    }

    @GetMapping("/store/{storeId}")
    public ResponseEntity<ApiResponse<List<SurpriseBoxDto>>> getStoreSurpriseBoxes(
            @PathVariable UUID storeId
    ) {
        var boxes = surpriseBoxService.getStoreSurpriseBoxes(storeId);
        return ResponseEntity.ok(ApiResponse.success(boxes));
    }

    @GetMapping("/{boxId}")
    public ResponseEntity<ApiResponse<SurpriseBoxDto>> getSurpriseBox(@PathVariable UUID boxId) {
        var box = surpriseBoxService.getSurpriseBox(boxId);
        return ResponseEntity.ok(ApiResponse.success(box));
    }

    /**
     * Admin endpoint to create a surprise box (used for seeding).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SurpriseBoxDto>> createSurpriseBox(
            @Valid @RequestBody SurpriseBoxCreateRequest request
    ) {
        var created = surpriseBoxService.createBox(request);
        return ResponseEntity
                .created(URI.create("/surprise-boxes/" + created.id()))
                .body(ApiResponse.success(created));
    }

    @PostMapping("/{boxId}/reserve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReservationResponse>> reserveSurpriseBox(
            @PathVariable UUID boxId,
            @RequestHeader("X-User-Id") String userId
    ) {
        UUID profileId = parseUserId(userId);
        var reservation = surpriseBoxService.reserveSurpriseBox(boxId, profileId);
        return ResponseEntity.ok(ApiResponse.success(reservation));
    }

    private UUID parseUserId(String userId) {
        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.INVALID_REQUEST, "Invalid X-User-Id header");
        }
    }
}
