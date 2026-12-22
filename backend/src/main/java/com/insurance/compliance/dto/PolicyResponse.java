package com.insurance.compliance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Read-only reference policy representation exposed by GET /api/policies.
 */
public record PolicyResponse(
        @JsonProperty("policy_id") String policyId,
        @JsonProperty("effective_date") LocalDate effectiveDate,
        @JsonProperty("expiration_date") LocalDate expirationDate,
        @JsonProperty("covered_types") List<String> coveredTypes,
        @JsonProperty("coverages") Map<String, CoverageTermsResponse> coverages
) {
    public record CoverageTermsResponse(
            @JsonProperty("coverage_limit") BigDecimal coverageLimit,
            @JsonProperty("deductible") BigDecimal deductible
    ) {
    }
}
