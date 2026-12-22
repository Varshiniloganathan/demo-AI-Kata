package com.insurance.compliance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.UUID;

/**
 * Summary and per-row results returned by the batch CSV evaluation endpoint.
 */
public record BatchEvaluationResponse(
        @JsonProperty("batch_id") UUID batchId,
        @JsonProperty("total_claims") int totalClaims,
        @JsonProperty("compliant_count") int compliantCount,
        @JsonProperty("non_compliant_count") int nonCompliantCount,
        @JsonProperty("needs_manual_review_count") int needsManualReviewCount,
        @JsonProperty("results") List<ClaimEvaluationResponse> results
) {
}
