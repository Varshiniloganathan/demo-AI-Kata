export type ComplianceStatus = 'Compliant' | 'Non-Compliant' | 'Needs Manual Review';

export interface ClaimEvaluationRequest {
  policy_id: string;
  claim_type: string;
  amount: string;
  incident_date: string;
}

export interface ClaimEvaluationResponse {
  id: number;
  batch_id: string | null;
  policy_id: string;
  claim_type: string;
  amount: string;
  incident_date: string;
  compliance_status: ComplianceStatus;
  reason: string;
  payable_amount: number | null;
  evaluated_at: string;
}

export interface BatchEvaluationResponse {
  batch_id: string;
  total_claims: number;
  compliant_count: number;
  non_compliant_count: number;
  needs_manual_review_count: number;
  results: ClaimEvaluationResponse[];
}

export interface CoverageTermsResponse {
  coverage_limit: number;
  deductible: number;
}

export interface PolicyResponse {
  policy_id: string;
  effective_date: string;
  expiration_date: string;
  covered_types: string[];
  coverages: Record<string, CoverageTermsResponse>;
}

export interface ApiErrorResponse {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}
