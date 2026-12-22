package com.insurance.compliance.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Outcome of evaluating a claim against policy compliance rules.
 */
public enum ComplianceStatus {
    COMPLIANT("Compliant"),
    NON_COMPLIANT("Non-Compliant"),
    NEEDS_MANUAL_REVIEW("Needs Manual Review");

    private final String displayName;

    ComplianceStatus(String displayName) {
        this.displayName = displayName;
    }

    @JsonValue
    public String getDisplayName() {
        return displayName;
    }

    @JsonCreator
    public static ComplianceStatus fromDisplayName(String value) {
        if (value == null) {
            return null;
        }
        for (ComplianceStatus status : values()) {
            if (status.displayName.equalsIgnoreCase(value.trim()) || status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown compliance status: " + value);
    }
}
