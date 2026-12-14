package com.medipoint.dto;

import com.medipoint.model.PurchaseStatus;
import jakarta.validation.constraints.NotNull;

public class PurchaseStatusUpdateDto {

    @NotNull(message = "Target status is required")
    private PurchaseStatus status;

    public PurchaseStatusUpdateDto() {}

    public PurchaseStatusUpdateDto(PurchaseStatus status) {
        this.status = status;
    }

    public PurchaseStatus getStatus() { return status; }
    public void setStatus(PurchaseStatus status) { this.status = status; }
}
