package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.response.ApiResponse;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/surprise-boxes")
@RequiredArgsConstructor
@Validated
public class SurpriseBoxController {

    private final SurpriseBoxUseCase surpriseBoxUseCase;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SurpriseBoxDto>>> getSurpriseBoxes(
            @RequestParam @Min(-90) @Max(90) double lat,
            @RequestParam @Min(-180) @Max(180) double lng,
            @RequestParam(defaultValue = "5000") @Min(1) @Max(50000) double radius
    ) {
        List<SurpriseBoxDto> boxes = surpriseBoxUseCase.findNearby(lat, lng, radius).stream()
                .map(SurpriseBoxRestMapper::toDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(boxes));
    }

    @GetMapping("/store/{storeId}")
    public ResponseEntity<ApiResponse<List<SurpriseBoxDto>>> getStoreSurpriseBoxes(
            @PathVariable UUID storeId
    ) {
        List<SurpriseBoxDto> boxes = surpriseBoxUseCase.findByStore(new StoreId(storeId)).stream()
                .map(SurpriseBoxRestMapper::toDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(boxes));
    }

    @GetMapping("/{boxId}")
    public ResponseEntity<ApiResponse<SurpriseBoxDto>> getSurpriseBox(@PathVariable UUID boxId) {
        SurpriseBox box = surpriseBoxUseCase.getById(new SurpriseBoxId(boxId));
        return ResponseEntity.ok(ApiResponse.success(SurpriseBoxRestMapper.toDto(box)));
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
        SurpriseBox created = surpriseBoxUseCase.createBox(SurpriseBoxRestMapper.toCommand(request));
        return ResponseEntity
                .created(URI.create("/surprise-boxes/" + created.id().value()))
                .body(ApiResponse.success(SurpriseBoxRestMapper.toDto(created)));
    }

    @PostMapping("/{boxId}/reserve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReservationResponse>> reserveSurpriseBox(
            @PathVariable UUID boxId,
            @RequestHeader("X-User-Id") String userId
    ) {
        ProfileId profileId = new ProfileId(parseUserId(userId));
        Reservation reservation = surpriseBoxUseCase.reserve(new SurpriseBoxId(boxId), profileId);
        return ResponseEntity.ok(ApiResponse.success(
                SurpriseBoxRestMapper.toReservationResponse(reservation)));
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
