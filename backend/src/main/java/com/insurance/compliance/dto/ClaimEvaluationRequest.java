package com.insurance.compliance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Raw single-claim evaluation request DTO. Accepts unvalidated scalar values
 * so incomplete or malformed fields are evaluated by BR1 rather than rejected with HTTP 400.
 */
public class ClaimEvaluationRequest {

    @JsonProperty("policy_id")
    private String policyId;

    @JsonProperty("claim_type")
    private String claimType;

    @JsonProperty("amount")
    private JsonNode amount;

    @JsonProperty("incident_date")
    private String incidentDate;

    public ClaimEvaluationRequest() {
    }

    public ClaimEvaluationRequest(String policyId, String claimType, JsonNode amount, String incidentDate) {
        this.policyId = policyId;
        this.claimType = claimType;
        this.amount = amount;
        this.incidentDate = incidentDate;
    }

    public String getPolicyId() {
        return policyId;
    }

    public void setPolicyId(String policyId) {
        this.policyId = policyId;
    }

    public String getClaimType() {
        return claimType;
    }

    public void setClaimType(String claimType) {
        this.claimType = claimType;
    }

    public JsonNode getAmount() {
        return amount;
    }

    public void setAmount(JsonNode amount) {
        this.amount = amount;
    }

    public String getIncidentDate() {
        return incidentDate;
    }

    public void setIncidentDate(String incidentDate) {
        this.incidentDate = incidentDate;
    }

    /**
     * Converts the raw JSON amount node into a string representation for evaluation and persistence.
     * Non-scalar JSON nodes (objects, arrays, booleans) are treated as invalid markers.
     */
    public String extractRawAmount() {
        if (amount == null || amount.isNull()) {
            return null;
        }
        if (amount.isContainerNode() || amount.isBoolean()) {
            return amount.toString();
        }
        return amount.asText();
    }

    public boolean isAmountScalarOrNull() {
        return amount == null || amount.isNull() || amount.isNumber() || amount.isTextual();
    }
}
