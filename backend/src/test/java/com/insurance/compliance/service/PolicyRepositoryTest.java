package com.insurance.compliance.service;

import com.insurance.compliance.domain.Policy;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyRepositoryTest {

    @Test
    void loadsSamplePoliciesCsvFromClasspath() {
        PolicyRepository repository = new PolicyRepository(
                new DefaultResourceLoader(),
                "classpath:sample_policies.csv"
        );
        repository.loadPolicies();

        assertThat(repository.findAll()).hasSize(4);

        Policy pol1001 = repository.findByPolicyId("pol-1001").orElseThrow();
        assertThat(pol1001.policyId()).isEqualTo("POL-1001");
        assertThat(pol1001.effectiveDate()).isEqualTo(LocalDate.of(2024, 1, 1));
        assertThat(pol1001.expirationDate()).isEqualTo(LocalDate.of(2025, 12, 31));
        assertThat(pol1001.coveredTypes()).containsExactly("Auto", "Property");
        assertThat(pol1001.findCoverageTerms("AUTO")).get().satisfies(terms -> {
            assertThat(terms.coverageLimit()).isEqualByComparingTo(new BigDecimal("50000"));
            assertThat(terms.deductible()).isEqualByComparingTo(new BigDecimal("500"));
        });
    }

    @Test
    void failsFastWhenRequiredHeaderMissing() {
        String csv = """
                policy_id,effective_date,covered_types,coverage_limit_auto,deductible_auto
                POL-1,2024-01-01,Auto,50000,500
                """;
        assertThatThrownBy(() -> parse(csv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expiration_date");
    }

    @Test
    void failsFastWhenExpirationBeforeEffectiveDate() {
        String csv = """
                policy_id,effective_date,expiration_date,covered_types,coverage_limit_auto,deductible_auto
                POL-1,2025-01-01,2024-01-01,Auto,50000,500
                """;
        assertThatThrownBy(() -> parse(csv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expiration_date is before effective_date");
    }

    @Test
    void failsFastWhenCoverageColumnMissingForDeclaredType() {
        String csv = """
                policy_id,effective_date,expiration_date,covered_types,coverage_limit_auto,deductible_auto
                POL-1,2024-01-01,2025-01-01,Auto;Property,50000,500
                """;
        assertThatThrownBy(() -> parse(csv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Property");
    }

    @Test
    void failsFastWhenDuplicatePolicyIdPresent() {
        String csv = """
                policy_id,effective_date,expiration_date,covered_types,coverage_limit_auto,deductible_auto
                POL-1,2024-01-01,2025-01-01,Auto,50000,500
                pol-1,2024-02-01,2025-02-01,Auto,60000,500
                """;
        assertThatThrownBy(() -> parse(csv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate policy_id");
    }

    @Test
    void failsFastWhenLimitIsNegative() {
        String csv = """
                policy_id,effective_date,expiration_date,covered_types,coverage_limit_auto,deductible_auto
                POL-1,2024-01-01,2025-01-01,Auto,-100,500
                """;
        assertThatThrownBy(() -> parse(csv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Negative value");
    }

    private static Map<String, Policy> parse(String csv) throws IOException {
        return PolicyRepository.parsePolicies(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
