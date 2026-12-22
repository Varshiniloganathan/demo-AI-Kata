package com.insurance.compliance.controller;

import com.insurance.compliance.domain.Policy;
import com.insurance.compliance.dto.PolicyResponse;
import com.insurance.compliance.service.PolicyRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Exposes loaded reference policies for UI inspection and policy ID suggestions.
 */
@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyRepository policyRepository;

    public PolicyController(PolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
    }

    @GetMapping
    public List<PolicyResponse> listPolicies() {
        return policyRepository.findAll().stream()
                .map(PolicyController::toResponse)
                .toList();
    }

    private static PolicyResponse toResponse(Policy policy) {
        Map<String, PolicyResponse.CoverageTermsResponse> coverages = new LinkedHashMap<>();
        for (String type : policy.coveredTypes()) {
            var terms = policy.coveragesByType().get(type.toLowerCase(Locale.ROOT));
            if (terms != null) {
                coverages.put(type, new PolicyResponse.CoverageTermsResponse(terms.coverageLimit(), terms.deductible()));
            }
        }
        return new PolicyResponse(
                policy.policyId(),
                policy.effectiveDate(),
                policy.expirationDate(),
                List.copyOf(policy.coveredTypes()),
                coverages
        );
    }
}
