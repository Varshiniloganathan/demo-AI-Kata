package com.insurance.compliance.domain;

import java.math.BigDecimal;

/**
 * Coverage limit and deductible terms for a specific claim type under a policy.
 */
public record CoverageTerms(BigDecimal coverageLimit, BigDecimal deductible) {
}
