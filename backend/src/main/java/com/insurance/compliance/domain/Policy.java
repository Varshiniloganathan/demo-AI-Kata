package com.insurance.compliance.domain;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable reference insurance policy loaded from policy CSV data.
 */
public record Policy(
        String policyId,
        LocalDate effectiveDate,
        LocalDate expirationDate,
        Set<String> coveredTypes,
        Map<String, CoverageTerms> coveragesByType
) {

    public Policy {
        coveredTypes = Collections.unmodifiableSet(new LinkedHashSet<>(coveredTypes));
        Map<String, CoverageTerms> normalized = new LinkedHashMap<>();
        coveragesByType.forEach((key, value) -> normalized.put(key.toLowerCase(Locale.ROOT), value));
        coveragesByType = Collections.unmodifiableMap(normalized);
    }

    public boolean isIncidentWithinPeriod(LocalDate incidentDate) {
        return !incidentDate.isBefore(effectiveDate) && !incidentDate.isAfter(expirationDate);
    }

    public Optional<CoverageTerms> findCoverageTerms(String claimType) {
        if (claimType == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(coveragesByType.get(claimType.trim().toLowerCase(Locale.ROOT)));
    }
}
