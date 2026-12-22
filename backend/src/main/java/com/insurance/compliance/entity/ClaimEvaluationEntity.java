package com.insurance.compliance.entity;

import com.insurance.compliance.domain.ComplianceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity storing evaluated claim submissions and their compliance outcomes.
 */
@Entity
@Table(name = "claim_evaluations")
public class ClaimEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_id")
    private UUID batchId;

    @Column(name = "policy_id")
    private String policyId;

    @Column(name = "claim_type")
    private String claimType;

    @Column(name = "raw_amount")
    private String rawAmount;

    @Column(name = "incident_date")
    private String incidentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "compliance_status", nullable = false)
    private ComplianceStatus complianceStatus;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "payable_amount", precision = 19, scale = 4)
    private BigDecimal payableAmount;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    protected ClaimEvaluationEntity() {
    }

    public ClaimEvaluationEntity(
            UUID batchId,
            String policyId,
            String claimType,
            String rawAmount,
            String incidentDate,
            ComplianceStatus complianceStatus,
            String reason,
            BigDecimal payableAmount,
            Instant evaluatedAt
    ) {
        this.batchId = batchId;
        this.policyId = policyId;
        this.claimType = claimType;
        this.rawAmount = rawAmount;
        this.incidentDate = incidentDate;
        this.complianceStatus = complianceStatus;
        this.reason = reason;
        this.payableAmount = payableAmount;
        this.evaluatedAt = evaluatedAt;
    }

    public Long getId() {
        return id;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public String getPolicyId() {
        return policyId;
    }

    public String getClaimType() {
        return claimType;
    }

    public String getRawAmount() {
        return rawAmount;
    }

    public String getIncidentDate() {
        return incidentDate;
    }

    public ComplianceStatus getComplianceStatus() {
        return complianceStatus;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getPayableAmount() {
        return payableAmount;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }
}
