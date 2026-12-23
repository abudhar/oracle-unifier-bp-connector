package com.abudhar.unifier.api;

import com.abudhar.unifier.model.UnifierModels.BatchReport;
import com.abudhar.unifier.model.UnifierModels.BpRecord;
import com.abudhar.unifier.model.UnifierModels.BpmnSyncCommand;
import com.abudhar.unifier.model.UnifierModels.BpmnSyncResult;
import com.abudhar.unifier.model.UnifierModels.CreateBpRequest;
import com.abudhar.unifier.service.UnifierIntegrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/unifier")
@Tag(name = "Oracle Unifier BP Connector", description = "Business Process REST integration, CSV batch import, and BPMN sync hooks")
public class UnifierController {

    private final UnifierIntegrationService service;

    public UnifierController(UnifierIntegrationService service) {
        this.service = service;
    }

    @PostMapping("/bp-records")
    @Operation(summary = "Create an Oracle Unifier BP record (supports idempotencyKey)")
    public ResponseEntity<BpRecord> create(@Valid @RequestBody CreateBpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createIdempotent(request));
    }

    @GetMapping("/bp-records")
    @Operation(summary = "List BP records")
    public List<BpRecord> list() {
        return service.listAll();
    }

    @GetMapping("/bp-records/{recordNo}")
    @Operation(summary = "Fetch a BP record by recordNo")
    public ResponseEntity<BpRecord> get(@PathVariable String recordNo) {
        return service.findByRecordNo(recordNo)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping(value = "/batches/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload CSV batch to create Unifier BP records with partial-error reporting and deduplication")
    public BatchReport ingestCsv(
            @RequestParam(defaultValue = "Cost_Allocation_BP") String bpName,
            @RequestParam("file") MultipartFile file
    ) throws IOException {
        String csv = new String(file.getBytes(), StandardCharsets.UTF_8);
        return service.ingestCsvBatch(bpName, csv);
    }

    @GetMapping("/batches/{batchId}/report")
    @Operation(summary = "Retrieve batch ingestion report")
    public ResponseEntity<BatchReport> report(@PathVariable String batchId) {
        return service.getBatchReport(batchId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/bpmn/sync")
    @Operation(summary = "Camunda / BPMN service-task hook to create and transition a Unifier BP record")
    public BpmnSyncResult syncFromBpmn(@Valid @RequestBody BpmnSyncCommand command) {
        return service.handleBpmnTask(command);
    }
}
