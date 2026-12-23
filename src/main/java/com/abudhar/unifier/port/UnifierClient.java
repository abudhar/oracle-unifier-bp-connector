package com.abudhar.unifier.port;

import com.abudhar.unifier.model.UnifierModels.BpRecord;
import com.abudhar.unifier.model.UnifierModels.CreateBpRequest;

import java.util.List;
import java.util.Optional;

public interface UnifierClient {
    BpRecord createBpRecord(CreateBpRequest request);
    Optional<BpRecord> findByRecordNo(String recordNo);
    List<BpRecord> listAll();
    BpRecord updateStatus(String recordNo, String targetStatus);
}
