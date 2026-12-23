package com.abudhar.unifier.adapter;

import com.abudhar.unifier.model.UnifierModels.BpLineItem;
import com.abudhar.unifier.model.UnifierModels.BpRecord;
import com.abudhar.unifier.model.UnifierModels.CreateBpRequest;
import com.abudhar.unifier.port.UnifierClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory stub mirroring Oracle Primavera Unifier REST WS v1 (/ws/rest/service/v1/bp/record/{bpName}).
 * Swap with a RestClient-backed implementation targeting a live Unifier tenant in production.
 */
@Component
public class InMemoryUnifierAdapter implements UnifierClient {

    private final Map<String, BpRecord> store = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger(1001);

    @Override
    public BpRecord createBpRecord(CreateBpRequest request) {
        String recordNo = "BP-" + request.projectNumber().toUpperCase() + "-" + sequence.getAndIncrement();
        BigDecimal total = request.lineItems().stream()
                .map(BpLineItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BpRecord record = new BpRecord(
                recordNo,
                request.bpName(),
                request.projectNumber(),
                request.vendorCode(),
                request.currency().toUpperCase(),
                "Submitted",
                total,
                List.copyOf(request.lineItems()),
                request.customFields() == null ? Map.of() : Map.copyOf(request.customFields()),
                Instant.now()
        );
        store.put(recordNo, record);
        return record;
    }

    @Override
    public Optional<BpRecord> findByRecordNo(String recordNo) {
        return Optional.ofNullable(store.get(recordNo));
    }

    @Override
    public List<BpRecord> listAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public BpRecord updateStatus(String recordNo, String targetStatus) {
        BpRecord existing = store.get(recordNo);
        if (existing == null) {
            throw new IllegalArgumentException("Unifier BP record not found: " + recordNo);
        }
        BpRecord updated = new BpRecord(
                existing.recordNo(),
                existing.bpName(),
                existing.projectNumber(),
                existing.vendorCode(),
                existing.currency(),
                targetStatus,
                existing.totalAmount(),
                existing.lineItems(),
                existing.customFields(),
                existing.createdAt()
        );
        store.put(recordNo, updated);
        return updated;
    }
}
