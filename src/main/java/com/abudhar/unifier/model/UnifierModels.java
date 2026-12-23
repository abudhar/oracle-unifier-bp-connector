package com.abudhar.unifier.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class UnifierModels {
    private UnifierModels() {}

    public record BpLineItem(
            @NotBlank String costCode,
            @NotBlank String description,
            @NotNull @Positive BigDecimal quantity,
            @NotNull @DecimalMin("0.01") BigDecimal unitCost
    ) {
        public BigDecimal lineTotal() {
            return quantity.multiply(unitCost);
        }
    }

    public record CreateBpRequest(
            @NotBlank String bpName,
            @NotBlank String projectNumber,
            @NotBlank String vendorCode,
            @NotBlank String currency,
            String idempotencyKey,
            @NotEmpty @Valid List<BpLineItem> lineItems,
            Map<String, String> customFields
    ) {}

    public record BpRecord(
            String recordNo,
            String bpName,
            String projectNumber,
            String vendorCode,
            String currency,
            String status,
            BigDecimal totalAmount,
            List<BpLineItem> lineItems,
            Map<String, String> customFields,
            Instant createdAt
    ) {}

    public record BatchRowError(int rowNumber, String rawLine, String reason) {}

    public record BatchReport(
            String batchId,
            int totalRows,
            int succeeded,
            int skippedDuplicates,
            int failed,
            List<String> createdRecordNos,
            List<BatchRowError> errors,
            Instant processedAt
    ) {}

    public record BpmnSyncCommand(
            @NotBlank String processInstanceId,
            @NotBlank String bpName,
            @NotBlank String projectNumber,
            @NotBlank String vendorCode,
            @NotBlank String targetStatus
    ) {}

    public record BpmnSyncResult(
            String processInstanceId,
            String recordNo,
            String status,
            boolean synced
    ) {}
}
