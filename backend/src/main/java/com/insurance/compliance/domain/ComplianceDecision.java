package com.insurance.compliance.domain;

import java.math.BigDecimal;

/**
 * Stateless evaluation result produced by the compliance engine before persistence.
 */
public record ComplianceDecision(
        ComplianceStatus status,
        String reason,
        BigDecimal payableAmount
) {
}
