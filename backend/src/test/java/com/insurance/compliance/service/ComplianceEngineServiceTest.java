package com.insurance.compliance.service;

import com.insurance.compliance.domain.ComplianceDecision;
import com.insurance.compliance.domain.ComplianceStatus;
import com.insurance.compliance.domain.CoverageTerms;
import com.insurance.compliance.domain.Policy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceEngineServiceTest {

    private ComplianceEngineService engine;

    @BeforeEach
    void setUp() {
        Policy pol1001 = new Policy(
                "POL-1001",
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2025, 12, 31),
                Set.of("Auto", "Property"),
                Map.of(
                        "auto", new CoverageTerms(new BigDecimal("50000"), new BigDecimal("500")),
                        "property", new CoverageTerms(new BigDecimal("100000"), new BigDecimal("1000"))
                )
        );
        Policy pol1003 = new Policy(
                "POL-1003",
                LocalDate.of(2023, 6, 1),
                LocalDate.of(2024, 6, 1),
                Set.of("Auto"),
                Map.of("auto", new CoverageTerms(new BigDecimal("30000"), new BigDecimal("1000")))
        );
        PolicyRepository repository = new PolicyRepository(Map.of(
                "pol-1001", pol1001,
                "pol-1003", pol1003
        ));
        engine = new ComplianceEngineService(repository);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", textBlock = """
            NULL     | Auto | 1000 | 2024-06-15
            '  '     | Auto | 1000 | 2024-06-15
            POL-1001 | NULL | 1000 | 2024-06-15
            POL-1001 | '  ' | 1000 | 2024-06-15
            POL-1001 | Auto | NULL | 2024-06-15
            POL-1001 | Auto | 0    | 2024-06-15
            POL-1001 | Auto | -50  | 2024-06-15
            POL-1001 | Auto | abc  | 2024-06-15
            POL-1001 | Auto | NaN  | 2024-06-15
            POL-1001 | Auto | Infinity | 2024-06-15
            POL-1001 | Auto | 1000 | NULL
            POL-1001 | Auto | 1000 | 2024-13-01
            POL-1001 | Auto | 1000 | 06/15/2024
            """)
    void br1IncompleteOrInvalidDataRoutesToManualReview(
            String policyId,
            String claimType,
            String amount,
            String incidentDate
    ) {
        ComplianceDecision decision = engine.evaluate(policyId, claimType, amount, true, incidentDate);

        assertThat(decision.status()).isEqualTo(ComplianceStatus.NEEDS_MANUAL_REVIEW);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_INCOMPLETE_DATA);
        assertThat(decision.payableAmount()).isNull();
    }

    @Test
    void br1NonScalarAmountRoutesToManualReview() {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Auto", "{\"v\":10}", false, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.NEEDS_MANUAL_REVIEW);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_INCOMPLETE_DATA);
        assertThat(decision.payableAmount()).isNull();
    }

    @Test
    void br2UnknownPolicyRoutesToManualReview() {
        ComplianceDecision decision = engine.evaluate("POL-9999", "Auto", "1000", true, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.NEEDS_MANUAL_REVIEW);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_POLICY_NOT_FOUND);
        assertThat(decision.payableAmount()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2023-05-31", "2024-06-02", "2024-08-10"})
    void br3OutsidePolicyPeriodIsNonCompliant(String incidentDate) {
        // POL-1003 covers 2023-06-01..2024-06-01; even with uncovered type Health, BR3 short-circuits first.
        ComplianceDecision decision = engine.evaluate("POL-1003", "Health", "15000", true, incidentDate);

        assertThat(decision.status()).isEqualTo(ComplianceStatus.NON_COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_OUTSIDE_PERIOD);
        assertThat(decision.payableAmount()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2024-01-01", "2025-12-31"})
    void br3ExactBoundaryDatesAreInclusive(String boundaryDate) {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Auto", "1000", true, boundaryDate);

        assertThat(decision.status()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(decision.payableAmount()).isEqualByComparingTo("500");
    }

    @Test
    void br4UncoveredClaimTypeIsNonCompliant() {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Health", "5000", true, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.NON_COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_UNCOVERED_TYPE);
        assertThat(decision.payableAmount()).isNull();
    }

    @Test
    void br5Example1CappedAtPolicyLimit() {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Auto", "60000", true, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_CAPPED_AT_LIMIT);
        assertThat(decision.payableAmount()).isEqualByComparingTo("49500");
    }

    @Test
    void br5ExactLimitIsNotMarkedCapped() {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Auto", "50000", true, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_COMPLIANT);
        assertThat(decision.payableAmount()).isEqualByComparingTo("49500");
    }

    @ParameterizedTest
    @ValueSource(strings = {"500", "250", "0.01"})
    void br5AtOrBelowDeductibleYieldsZeroPayout(String amount) {
        ComplianceDecision decision = engine.evaluate("POL-1001", "Auto", amount, true, "2024-06-15");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_ZERO_PAYOUT);
        assertThat(decision.payableAmount()).isEqualByComparingTo("0");
    }

    @Test
    void matchesPolicyIdAndClaimTypeCaseInsensitivelyWithWhitespace() {
        ComplianceDecision decision = engine.evaluate("  pol-1001 ", "  auto ", "2000", true, " 2024-06-15 ");

        assertThat(decision.status()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(decision.reason()).isEqualTo(ComplianceEngineService.REASON_COMPLIANT);
        assertThat(decision.payableAmount()).isEqualByComparingTo("1500");
    }
}
