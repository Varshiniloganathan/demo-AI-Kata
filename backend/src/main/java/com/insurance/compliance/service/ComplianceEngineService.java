package com.insurance.compliance.service;

import com.insurance.compliance.domain.ComplianceDecision;
import com.insurance.compliance.domain.ComplianceStatus;
import com.insurance.compliance.domain.CoverageTerms;
import com.insurance.compliance.domain.Policy;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Stateless compliance engine implementing business rules BR1 through BR5 in strict short-circuit order.
 */
@Service
public class ComplianceEngineService {

    static final String REASON_INCOMPLETE_DATA = "Incomplete or invalid claim data.";
    static final String REASON_POLICY_NOT_FOUND = "Policy not found.";
    static final String REASON_OUTSIDE_PERIOD = "Incident occurred outside the policy's coverage period.";
    static final String REASON_UNCOVERED_TYPE = "Policy does not cover this claim type.";
    static final String REASON_CAPPED_AT_LIMIT = "Payable amount capped at policy limit";
    static final String REASON_ZERO_PAYOUT = "No payout due — claim amount does not exceed deductible";
    static final String REASON_COMPLIANT = "Claim complies with policy terms.";

    private final PolicyRepository policyRepository;

    public ComplianceEngineService(PolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
    }

    public ComplianceDecision evaluate(
            String rawPolicyId,
            String rawClaimType,
            String rawAmount,
            boolean isAmountScalarOrNull,
            String rawIncidentDate
    ) {
        // BR1: Data Completeness
        String policyId = trimToNull(rawPolicyId);
        String claimType = trimToNull(rawClaimType);
        BigDecimal amount = isAmountScalarOrNull ? parsePositiveAmount(rawAmount) : null;
        LocalDate incidentDate = parseIsoDate(rawIncidentDate);

        if (policyId == null || claimType == null || amount == null || incidentDate == null) {
            return new ComplianceDecision(ComplianceStatus.NEEDS_MANUAL_REVIEW, REASON_INCOMPLETE_DATA, null);
        }

        // BR2: Policy Lookup
        Optional<Policy> maybePolicy = policyRepository.findByPolicyId(policyId);
        if (maybePolicy.isEmpty()) {
            return new ComplianceDecision(ComplianceStatus.NEEDS_MANUAL_REVIEW, REASON_POLICY_NOT_FOUND, null);
        }
        Policy policy = maybePolicy.get();

        // BR3: Policy Period (inclusive boundaries)
        if (!policy.isIncidentWithinPeriod(incidentDate)) {
            return new ComplianceDecision(ComplianceStatus.NON_COMPLIANT, REASON_OUTSIDE_PERIOD, null);
        }

        // BR4: Coverage Type
        Optional<CoverageTerms> maybeTerms = policy.findCoverageTerms(claimType);
        if (maybeTerms.isEmpty()) {
            return new ComplianceDecision(ComplianceStatus.NON_COMPLIANT, REASON_UNCOVERED_TYPE, null);
        }
        CoverageTerms terms = maybeTerms.get();

        // BR5: Payable Amount
        BigDecimal cappedAmount = amount.min(terms.coverageLimit());
        BigDecimal payableAmount = cappedAmount.subtract(terms.deductible()).max(BigDecimal.ZERO);
        if (payableAmount.compareTo(BigDecimal.ZERO) == 0) {
            return new ComplianceDecision(ComplianceStatus.COMPLIANT, REASON_ZERO_PAYOUT, BigDecimal.ZERO);
        }
        if (amount.compareTo(terms.coverageLimit()) > 0) {
            return new ComplianceDecision(ComplianceStatus.COMPLIANT, REASON_CAPPED_AT_LIMIT, payableAmount);
        }
        return new ComplianceDecision(ComplianceStatus.COMPLIANT, REASON_COMPLIANT, payableAmount);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static BigDecimal parsePositiveAmount(String rawAmount) {
        String trimmed = trimToNull(rawAmount);
        if (trimmed == null) {
            return null;
        }
        if ("NaN".equalsIgnoreCase(trimmed)
                || "Infinity".equalsIgnoreCase(trimmed)
                || "+Infinity".equalsIgnoreCase(trimmed)
                || "-Infinity".equalsIgnoreCase(trimmed)) {
            return null;
        }
        try {
            BigDecimal parsed = new BigDecimal(trimmed);
            return parsed.compareTo(BigDecimal.ZERO) > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LocalDate parseIsoDate(String rawDate) {
        String trimmed = trimToNull(rawDate);
        if (trimmed == null) {
            return null;
        }
        try {
            return LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
