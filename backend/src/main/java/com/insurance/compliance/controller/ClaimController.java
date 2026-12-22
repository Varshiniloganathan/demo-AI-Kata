package com.insurance.compliance.controller;

import com.insurance.compliance.dto.BatchEvaluationResponse;
import com.insurance.compliance.dto.ClaimEvaluationRequest;
import com.insurance.compliance.dto.ClaimEvaluationResponse;
import com.insurance.compliance.service.ClaimEvaluationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST endpoints for evaluating single claims, batch CSV files, and viewing claim history.
 */
@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final ClaimEvaluationService claimEvaluationService;

    public ClaimController(ClaimEvaluationService claimEvaluationService) {
        this.claimEvaluationService = claimEvaluationService;
    }

    @PostMapping("/evaluate")
    public ClaimEvaluationResponse evaluateSingle(@RequestBody ClaimEvaluationRequest request) {
        return claimEvaluationService.evaluateSingle(request);
    }

    @PostMapping(value = "/evaluate-batch", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BatchEvaluationResponse evaluateBatch(@RequestParam("file") MultipartFile file) {
        return claimEvaluationService.evaluateBatch(file);
    }

    @GetMapping("/history")
    public List<ClaimEvaluationResponse> getHistory() {
        return claimEvaluationService.getHistory();
    }
}
