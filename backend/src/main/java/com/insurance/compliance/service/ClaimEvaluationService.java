package com.insurance.compliance.service;

import com.insurance.compliance.domain.ComplianceDecision;
import com.insurance.compliance.domain.ComplianceStatus;
import com.insurance.compliance.dto.BatchEvaluationResponse;
import com.insurance.compliance.dto.ClaimEvaluationRequest;
import com.insurance.compliance.dto.ClaimEvaluationResponse;
import com.insurance.compliance.entity.ClaimEvaluationEntity;
import com.insurance.compliance.repository.ClaimEvaluationRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates claim evaluation, batch CSV parsing, and SQLite persistence.
 */
@Service
public class ClaimEvaluationService {

    private static final List<String> REQUIRED_BATCH_HEADERS =
            List.of("policy_id", "claim_type", "amount", "incident_date");

    private final ComplianceEngineService complianceEngine;
    private final ClaimEvaluationRepository claimEvaluationRepository;

    public ClaimEvaluationService(
            ComplianceEngineService complianceEngine,
            ClaimEvaluationRepository claimEvaluationRepository
    ) {
        this.complianceEngine = complianceEngine;
        this.claimEvaluationRepository = claimEvaluationRepository;
    }

    @Transactional
    public ClaimEvaluationResponse evaluateSingle(ClaimEvaluationRequest request) {
        String rawAmount = request.extractRawAmount();
        ComplianceDecision decision = complianceEngine.evaluate(
                request.getPolicyId(),
                request.getClaimType(),
                rawAmount,
                request.isAmountScalarOrNull(),
                request.getIncidentDate()
        );

        ClaimEvaluationEntity entity = new ClaimEvaluationEntity(
                null,
                trimOrNull(request.getPolicyId()),
                trimOrNull(request.getClaimType()),
                trimOrNull(rawAmount),
                trimOrNull(request.getIncidentDate()),
                decision.status(),
                decision.reason(),
                decision.payableAmount(),
                Instant.now()
        );
        return toResponse(claimEvaluationRepository.save(entity));
    }

    @Transactional
    public BatchEvaluationResponse evaluateBatch(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidBatchFileException("Uploaded CSV file is missing or empty.");
        }

        List<ClaimEvaluationEntity> entities = parseAndEvaluateCsv(file);
        List<ClaimEvaluationEntity> saved = claimEvaluationRepository.saveAll(entities);

        int compliant = 0;
        int nonCompliant = 0;
        int needsReview = 0;
        List<ClaimEvaluationResponse> results = new ArrayList<>(saved.size());

        for (ClaimEvaluationEntity entity : saved) {
            if (entity.getComplianceStatus() == ComplianceStatus.COMPLIANT) {
                compliant++;
            } else if (entity.getComplianceStatus() == ComplianceStatus.NON_COMPLIANT) {
                nonCompliant++;
            } else {
                needsReview++;
            }
            results.add(toResponse(entity));
        }

        UUID batchId = saved.isEmpty() ? UUID.randomUUID() : saved.get(0).getBatchId();
        return new BatchEvaluationResponse(
                batchId,
                results.size(),
                compliant,
                nonCompliant,
                needsReview,
                results
        );
    }

    @Transactional(readOnly = true)
    public List<ClaimEvaluationResponse> getHistory() {
        return claimEvaluationRepository.findAllByOrderByEvaluatedAtDescIdDesc()
                .stream()
                .map(ClaimEvaluationService::toResponse)
                .toList();
    }

    private List<ClaimEvaluationEntity> parseAndEvaluateCsv(MultipartFile file) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreHeaderCase(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             CSVParser parser = new CSVParser(reader, format)) {

            Map<String, Integer> headerMap = parser.getHeaderMap();
            if (headerMap == null || headerMap.isEmpty()) {
                throw new InvalidBatchFileException("Uploaded CSV file is missing a header row.");
            }
            for (String required : REQUIRED_BATCH_HEADERS) {
                boolean present = headerMap.keySet().stream().anyMatch(h -> h.equalsIgnoreCase(required));
                if (!present) {
                    throw new InvalidBatchFileException(
                            "Missing required CSV header '" + required + "'. Expected: policy_id, claim_type, amount, incident_date");
                }
            }

            UUID batchId = UUID.randomUUID();
            Instant now = Instant.now();
            List<ClaimEvaluationEntity> entities = new ArrayList<>();

            for (CSVRecord record : parser) {
                String policyId = getOptionalColumn(record, "policy_id");
                String claimType = getOptionalColumn(record, "claim_type");
                String amount = getOptionalColumn(record, "amount");
                String incidentDate = getOptionalColumn(record, "incident_date");

                ComplianceDecision decision = complianceEngine.evaluate(policyId, claimType, amount, true, incidentDate);
                entities.add(new ClaimEvaluationEntity(
                        batchId,
                        policyId,
                        claimType,
                        amount,
                        incidentDate,
                        decision.status(),
                        decision.reason(),
                        decision.payableAmount(),
                        now
                ));
            }
            return entities;
        } catch (IOException ex) {
            throw new InvalidBatchFileException("Unable to read uploaded CSV file.", ex);
        }
    }

    private static String getOptionalColumn(CSVRecord record, String column) {
        if (!record.isMapped(column)) {
            return null;
        }
        return trimOrNull(record.get(column));
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static ClaimEvaluationResponse toResponse(ClaimEvaluationEntity entity) {
        return new ClaimEvaluationResponse(
                entity.getId(),
                entity.getBatchId(),
                entity.getPolicyId(),
                entity.getClaimType(),
                entity.getRawAmount(),
                entity.getIncidentDate(),
                entity.getComplianceStatus(),
                entity.getReason(),
                entity.getPayableAmount(),
                entity.getEvaluatedAt()
        );
    }
}
