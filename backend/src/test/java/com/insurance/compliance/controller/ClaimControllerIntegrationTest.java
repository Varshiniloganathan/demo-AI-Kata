package com.insurance.compliance.controller;

import com.insurance.compliance.repository.ClaimEvaluationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ClaimControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClaimEvaluationRepository claimEvaluationRepository;

    @BeforeEach
    void cleanDatabase() {
        claimEvaluationRepository.deleteAll();
    }

    @Test
    void evaluateSingleClaimExample1CompliantCapped() throws Exception {
        String body = """
                {
                  "policy_id": "POL-1001",
                  "claim_type": "Auto",
                  "amount": 60000,
                  "incident_date": "2024-06-15"
                }
                """;

        mockMvc.perform(post("/api/claims/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.batch_id").value(nullValue()))
                .andExpect(jsonPath("$.policy_id").value("POL-1001"))
                .andExpect(jsonPath("$.claim_type").value("Auto"))
                .andExpect(jsonPath("$.amount").value("60000"))
                .andExpect(jsonPath("$.incident_date").value("2024-06-15"))
                .andExpect(jsonPath("$.compliance_status").value("Compliant"))
                .andExpect(jsonPath("$.reason").value("Payable amount capped at policy limit"))
                .andExpect(jsonPath("$.payable_amount").value(49500));
    }

    @Test
    void evaluateSingleClaimExample2NonCompliantOutsidePeriod() throws Exception {
        String body = """
                {
                  "policy_id": "POL-1003",
                  "claim_type": "Auto",
                  "amount": "15000",
                  "incident_date": "2024-08-10"
                }
                """;

        mockMvc.perform(post("/api/claims/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compliance_status").value("Non-Compliant"))
                .andExpect(jsonPath("$.reason").value("Incident occurred outside the policy's coverage period."))
                .andExpect(jsonPath("$.payable_amount").value(nullValue()));
    }

    @Test
    void evaluateSingleClaimMalformedFieldsReturnHttp200NeedsManualReview() throws Exception {
        String body = """
                {
                  "policy_id": "",
                  "claim_type": "Auto",
                  "amount": "not-a-number",
                  "incident_date": "bad-date"
                }
                """;

        mockMvc.perform(post("/api/claims/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compliance_status").value("Needs Manual Review"))
                .andExpect(jsonPath("$.reason").value("Incomplete or invalid claim data."))
                .andExpect(jsonPath("$.payable_amount").value(nullValue()));
    }

    @Test
    void evaluateSingleClaimUnknownPolicyReturnsNeedsManualReview() throws Exception {
        String body = """
                {
                  "policy_id": "POL-UNKNOWN",
                  "claim_type": "Auto",
                  "amount": 1000,
                  "incident_date": "2024-06-15"
                }
                """;

        mockMvc.perform(post("/api/claims/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compliance_status").value("Needs Manual Review"))
                .andExpect(jsonPath("$.reason").value("Policy not found."))
                .andExpect(jsonPath("$.payable_amount").value(nullValue()));
    }

    @Test
    void evaluateSingleClaimMalformedJsonSyntaxReturnsHttp400() throws Exception {
        mockMvc.perform(post("/api/claims/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void evaluateBatchCsvPersistsAndSummarizesAllOutcomes() throws Exception {
        String csv = """
                policy_id,claim_type,amount,incident_date
                POL-1001,Auto,60000,2024-06-15
                POL-1001,Auto,300,2024-06-15
                POL-1003,Auto,15000,2024-08-10
                POL-1001,Health,2000,2024-06-15
                POL-9999,Auto,1000,2024-06-15
                POL-1001,Auto,-10,2024-06-15
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "claims.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/claims/evaluate-batch").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batch_id").value(notNullValue()))
                .andExpect(jsonPath("$.total_claims").value(6))
                .andExpect(jsonPath("$.compliant_count").value(2))
                .andExpect(jsonPath("$.non_compliant_count").value(2))
                .andExpect(jsonPath("$.needs_manual_review_count").value(2))
                .andExpect(jsonPath("$.results", hasSize(6)))
                .andExpect(jsonPath("$.results[0].payable_amount").value(49500))
                .andExpect(jsonPath("$.results[1].payable_amount").value(0))
                .andExpect(jsonPath("$.results[2].payable_amount").value(nullValue()));

        mockMvc.perform(get("/api/claims/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].batch_id").value(notNullValue()));
    }

    @Test
    void evaluateBatchMissingHeadersReturnsHttp400() throws Exception {
        String csv = """
                policy_id,claim_type,amount
                POL-1001,Auto,1000
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bad.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/claims/evaluate-batch").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void evaluateBatchEmptyFileReturnsHttp400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.csv",
                "text/csv",
                new byte[0]
        );

        mockMvc.perform(multipart("/api/claims/evaluate-batch").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listPoliciesReturnsLoadedPolicies() throws Exception {
        mockMvc.perform(get("/api/policies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].policy_id").value("POL-1001"))
                .andExpect(jsonPath("$[0].covered_types[0]").value("Auto"))
                .andExpect(jsonPath("$[0].coverages.Auto.coverage_limit").value(50000))
                .andExpect(jsonPath("$[0].coverages.Auto.deductible").value(500));
    }
}
