package com.abudhar.unifier;

import com.abudhar.unifier.adapter.InMemoryUnifierAdapter;
import com.abudhar.unifier.model.UnifierModels.BatchReport;
import com.abudhar.unifier.model.UnifierModels.BpmnSyncCommand;
import com.abudhar.unifier.model.UnifierModels.BpLineItem;
import com.abudhar.unifier.model.UnifierModels.CreateBpRequest;
import com.abudhar.unifier.service.UnifierIntegrationService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnifierIntegrationServiceTest {

    @Test
    void deduplicatesIdempotentBpCreationAndCalculatesTotal() {
        var service = new UnifierIntegrationService(new InMemoryUnifierAdapter(), 3);
        var req = new CreateBpRequest(
                "Vendor_Invoice_BP", "PRJ-01", "VEND-100", "INR", "key-1",
                List.of(new BpLineItem("CC-100", "Civil Works", new BigDecimal("2"), new BigDecimal("5000.00"))),
                Map.of("costCenter", "OPS")
        );

        var r1 = service.createIdempotent(req);
        var r2 = service.createIdempotent(req);

        assertEquals(r1.recordNo(), r2.recordNo());
        assertEquals(new BigDecimal("10000.00"), r1.totalAmount());
    }

    @Test
    void ingestsCsvBatchWithPartialErrorsAndDuplicateSkipping() {
        var service = new UnifierIntegrationService(new InMemoryUnifierAdapter(), 3);
        String csv = """
                projectNumber,vendorCode,currency,costCode,description,quantity,unitCost
                PRJ-01,V1,INR,CC-1,Concrete,10,1200.00
                PRJ-01,V1,INR,CC-1,Concrete,10,1200.00
                BAD_ROW_ONLY_TWO,COLS
                PRJ-02,V2,USD,CC-2,Consulting,-5,100.00
                """;

        BatchReport report = service.ingestCsvBatch("Cost_BP", csv);

        assertEquals(4, report.totalRows());
        assertEquals(1, report.succeeded());
        assertEquals(1, report.skippedDuplicates());
        assertEquals(2, report.failed());
        assertEquals(2, report.errors().size());
    }

    @Test
    void syncsCamundaBpmnTaskToUnifierStatus() {
        var service = new UnifierIntegrationService(new InMemoryUnifierAdapter(), 3);
        var res = service.handleBpmnTask(new BpmnSyncCommand(
                "proc-inst-42", "Approval_BP", "PRJ-09", "V9", "Approved"));

        assertTrue(res.synced());
        assertEquals("Approved", res.status());
        assertTrue(res.recordNo().startsWith("BP-PRJ-09-"));
    }
}
