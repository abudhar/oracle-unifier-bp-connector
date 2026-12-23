package com.abudhar.unifier.service;

import com.abudhar.unifier.model.UnifierModels.BatchReport;
import com.abudhar.unifier.model.UnifierModels.BatchRowError;
import com.abudhar.unifier.model.UnifierModels.BpLineItem;
import com.abudhar.unifier.model.UnifierModels.BpRecord;
import com.abudhar.unifier.model.UnifierModels.BpmnSyncCommand;
import com.abudhar.unifier.model.UnifierModels.BpmnSyncResult;
import com.abudhar.unifier.model.UnifierModels.CreateBpRequest;
import com.abudhar.unifier.port.UnifierClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class UnifierIntegrationService {

    private final UnifierClient unifierClient;
    private final int maxRetries;
    private final Map<String, BpRecord> idempotencyCache = new ConcurrentHashMap<>();
    private final Map<String, BatchReport> batchReports = new ConcurrentHashMap<>();

    public UnifierIntegrationService(
            UnifierClient unifierClient,
            @Value("${unifier.max-retries:3}") int maxRetries
    ) {
        this.unifierClient = unifierClient;
        this.maxRetries = maxRetries;
    }

    public BpRecord createIdempotent(CreateBpRequest request) {
        String key = request.idempotencyKey();
        if (key != null && !key.isBlank()) {
            BpRecord cached = idempotencyCache.get(key);
            if (cached != null) return cached;
        }
        BpRecord created = executeWithRetry(() -> unifierClient.createBpRecord(request));
        if (key != null && !key.isBlank()) {
            idempotencyCache.put(key, created);
        }
        return created;
    }

    public Optional<BpRecord> findByRecordNo(String recordNo) {
        return unifierClient.findByRecordNo(recordNo);
    }

    public List<BpRecord> listAll() {
        return unifierClient.listAll();
    }

    /**
     * Ingests CSV rows formatted as:
     * projectNumber,vendorCode,currency,costCode,description,quantity,unitCost
     */
    public BatchReport ingestCsvBatch(String bpName, String csvContent) {
        String batchId = "BATCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String[] lines = csvContent.split("\\R");
        int total = 0, succeeded = 0, skipped = 0, failed = 0;
        List<String> createdNos = new ArrayList<>();
        List<BatchRowError> errors = new ArrayList<>();

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i].trim();
            if (raw.isEmpty() || (i == 0 && raw.toLowerCase().startsWith("projectnumber,"))) {
                continue;
            }
            total++;
            try {
                String[] cols = raw.split(",", -1);
                if (cols.length < 7) {
                    throw new IllegalArgumentException("Expected 7 CSV columns, found " + cols.length);
                }
                String rowHash = sha256(bpName + "|" + raw);
                if (idempotencyCache.containsKey(rowHash)) {
                    skipped++;
                    continue;
                }
                BigDecimal qty = new BigDecimal(cols[5].trim());
                BigDecimal unitCost = new BigDecimal(cols[6].trim());
                if (qty.compareTo(BigDecimal.ZERO) <= 0 || unitCost.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new IllegalArgumentException("Quantity and unitCost must be positive");
                }
                CreateBpRequest req = new CreateBpRequest(
                        bpName,
                        cols[0].trim(),
                        cols[1].trim(),
                        cols[2].trim(),
                        rowHash,
                        List.of(new BpLineItem(cols[3].trim(), cols[4].trim(), qty, unitCost)),
                        Map.of("batchId", batchId)
                );
                BpRecord rec = createIdempotent(req);
                createdNos.add(rec.recordNo());
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
                errors.add(new BatchRowError(i + 1, raw, ex.getMessage()));
            }
        }

        BatchReport report = new BatchReport(batchId, total, succeeded, skipped, failed, createdNos, errors, Instant.now());
        batchReports.put(batchId, report);
        return report;
    }

    public Optional<BatchReport> getBatchReport(String batchId) {
        return Optional.ofNullable(batchReports.get(batchId));
    }

    /**
     * Camunda / BPMN 2.0 service-task hook syncing a workflow process instance into Unifier.
     */
    public BpmnSyncResult handleBpmnTask(BpmnSyncCommand command) {
        BpRecord record = createIdempotent(new CreateBpRequest(
                command.bpName(),
                command.projectNumber(),
                command.vendorCode(),
                "INR",
                "bpmn-" + command.processInstanceId(),
                List.of(new BpLineItem("CC-WORKFLOW", "BPMN-initiated BP record", BigDecimal.ONE, BigDecimal.ONE)),
                Map.of("processInstanceId", command.processInstanceId())
        ));
        BpRecord updated = unifierClient.updateStatus(record.recordNo(), command.targetStatus());
        return new BpmnSyncResult(command.processInstanceId(), updated.recordNo(), updated.status(), true);
    }

    private <T> T executeWithRetry(java.util.function.Supplier<T> action) {
        AtomicReference<RuntimeException> lastError = new AtomicReference<>();
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                lastError.set(ex);
            }
        }
        throw lastError.get();
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
