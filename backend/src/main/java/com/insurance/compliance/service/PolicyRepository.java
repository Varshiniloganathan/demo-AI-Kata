package com.insurance.compliance.service;

import com.insurance.compliance.domain.CoverageTerms;
import com.insurance.compliance.domain.Policy;
import jakarta.annotation.PostConstruct;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Loads reference policies from CSV at startup into an immutable in-memory index.
 */
@Repository
public class PolicyRepository {

    private static final Logger log = LoggerFactory.getLogger(PolicyRepository.class);
    private static final List<String> REQUIRED_BASE_HEADERS =
            List.of("policy_id", "effective_date", "expiration_date", "covered_types");

    private final ResourceLoader resourceLoader;
    private final String csvPath;
    private Map<String, Policy> policiesById = Collections.emptyMap();

    @Autowired
    public PolicyRepository(
            ResourceLoader resourceLoader,
            @Value("${app.policies.csv-path:classpath:sample_policies.csv}") String csvPath
    ) {
        this.resourceLoader = resourceLoader;
        this.csvPath = csvPath;
    }

    /**
     * Package-private constructor for unit testing with custom streams.
     */
    PolicyRepository(Map<String, Policy> policiesById) {
        this.resourceLoader = null;
        this.csvPath = null;
        this.policiesById = Collections.unmodifiableMap(new LinkedHashMap<>(policiesById));
    }

    @PostConstruct
    public void loadPolicies() {
        Resource resource = resourceLoader.getResource(csvPath);
        if (!resource.exists()) {
            throw new IllegalStateException("Policy CSV resource not found: " + csvPath);
        }
        try (InputStream is = resource.getInputStream()) {
            this.policiesById = parsePolicies(is);
            log.info("Loaded {} policies from {}", policiesById.size(), csvPath);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read policy CSV resource: " + csvPath, ex);
        }
    }

    public Optional<Policy> findByPolicyId(String policyId) {
        if (policyId == null || policyId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(policiesById.get(policyId.trim().toLowerCase(Locale.ROOT)));
    }

    public Collection<Policy> findAll() {
        return policiesById.values();
    }

    static Map<String, Policy> parsePolicies(InputStream inputStream) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreHeaderCase(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

        try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
             CSVParser parser = new CSVParser(reader, format)) {

            Map<String, Integer> headerMap = parser.getHeaderMap();
            if (headerMap == null || headerMap.isEmpty()) {
                throw new IllegalStateException("Policy CSV is missing a header row.");
            }
            for (String requiredHeader : REQUIRED_BASE_HEADERS) {
                if (!hasHeaderIgnoreCase(headerMap, requiredHeader)) {
                    throw new IllegalStateException("Policy CSV missing required header: " + requiredHeader);
                }
            }

            Map<String, Policy> loaded = new LinkedHashMap<>();
            for (CSVRecord record : parser) {
                Policy policy = parsePolicyRecord(record, headerMap);
                String normalizedId = policy.policyId().toLowerCase(Locale.ROOT);
                if (loaded.containsKey(normalizedId)) {
                    throw new IllegalStateException(
                            "Duplicate policy_id in policy CSV at row " + record.getRecordNumber() + ": " + policy.policyId());
                }
                loaded.put(normalizedId, policy);
            }

            if (loaded.isEmpty()) {
                throw new IllegalStateException("Policy CSV contains no policy records.");
            }
            return Collections.unmodifiableMap(loaded);
        }
    }

    private static Policy parsePolicyRecord(CSVRecord record, Map<String, Integer> headerMap) {
        long rowNum = record.getRecordNumber();
        String policyId = getRequiredValue(record, "policy_id", rowNum);
        LocalDate effectiveDate = parseDate(getRequiredValue(record, "effective_date", rowNum), "effective_date", rowNum);
        LocalDate expirationDate = parseDate(getRequiredValue(record, "expiration_date", rowNum), "expiration_date", rowNum);

        if (expirationDate.isBefore(effectiveDate)) {
            throw new IllegalStateException(
                    "Invalid policy period at row " + rowNum + ": expiration_date is before effective_date");
        }

        String rawCoveredTypes = getRequiredValue(record, "covered_types", rowNum);
        Set<String> coveredTypes = new LinkedHashSet<>();
        Map<String, CoverageTerms> coveragesByType = new LinkedHashMap<>();

        for (String token : rawCoveredTypes.split(";")) {
            String type = token.trim();
            if (type.isEmpty()) {
                continue;
            }
            String typeKey = type.toLowerCase(Locale.ROOT);
            String limitCol = "coverage_limit_" + typeKey;
            String deductibleCol = "deductible_" + typeKey;

            if (!hasHeaderIgnoreCase(headerMap, limitCol) || !hasHeaderIgnoreCase(headerMap, deductibleCol)) {
                throw new IllegalStateException(
                        "Policy CSV missing limit/deductible columns for covered type '" + type + "' at row " + rowNum);
            }

            BigDecimal limit = parseNonNegativeDecimal(getRequiredValue(record, limitCol, rowNum), limitCol, rowNum);
            BigDecimal deductible = parseNonNegativeDecimal(getRequiredValue(record, deductibleCol, rowNum), deductibleCol, rowNum);

            coveredTypes.add(type);
            coveragesByType.put(typeKey, new CoverageTerms(limit, deductible));
        }

        if (coveredTypes.isEmpty()) {
            throw new IllegalStateException("Policy CSV has no covered_types at row " + rowNum);
        }

        return new Policy(policyId, effectiveDate, expirationDate, coveredTypes, coveragesByType);
    }

    private static boolean hasHeaderIgnoreCase(Map<String, Integer> headerMap, String target) {
        return headerMap.keySet().stream().anyMatch(h -> h.equalsIgnoreCase(target));
    }

    private static String getRequiredValue(CSVRecord record, String column, long rowNum) {
        if (!record.isMapped(column)) {
            throw new IllegalStateException("Missing column '" + column + "' at row " + rowNum);
        }
        String value = record.get(column);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Blank value for '" + column + "' at row " + rowNum);
        }
        return value.trim();
    }

    private static LocalDate parseDate(String value, String column, long rowNum) {
        try {
            return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ex) {
            throw new IllegalStateException("Invalid date for '" + column + "' at row " + rowNum + ": " + value, ex);
        }
    }

    private static BigDecimal parseNonNegativeDecimal(String value, String column, long rowNum) {
        try {
            BigDecimal parsed = new BigDecimal(value);
            if (parsed.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalStateException("Negative value for '" + column + "' at row " + rowNum + ": " + value);
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid number for '" + column + "' at row " + rowNum + ": " + value, ex);
        }
    }
}
