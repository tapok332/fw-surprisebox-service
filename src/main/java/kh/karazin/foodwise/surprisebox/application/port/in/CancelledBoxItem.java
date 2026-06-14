package kh.karazin.foodwise.surprisebox.application.port.in;

import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;

/**
 * A cancelled order line whose stock must be restored.
 */
public record CancelledBoxItem(SurpriseBoxId boxId, int quantity) {}
