package com.insurance.compliance.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.insurance.compliance.domain.ComplianceStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Persisted evaluation outcome returned for single-claim, batch-row, and history endpoints.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ClaimEvaluationResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("batch_id") UUID batchId,
        @JsonProperty("policy_id") String policyId,
        @JsonProperty("claim_type") String claimType,
        @JsonProperty("amount") String amount,
        @JsonProperty("incident_date") String incidentDate,
        @JsonProperty("compliance_status") ComplianceStatus complianceStatus,
        @JsonProperty("reason") String reason,
        @JsonProperty("payable_amount") BigDecimal payableAmount,
        @JsonProperty("evaluated_at") Instant evaluatedAt
) {
}
