import { createContext, useContext, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type {
  ApiErrorResponse,
  BatchEvaluationResponse,
  ClaimEvaluationRequest,
  ClaimEvaluationResponse,
  PolicyResponse,
} from '@/types/compliance';

const COMPLIANCE_QUERY_KEYS = {
  policies: ['policies'] as const,
  history: ['claims', 'history'] as const,
};

export class ApiClientError extends Error {
  readonly status: number;
  readonly details?: ApiErrorResponse;

  constructor(message: string, status: number, details?: ApiErrorResponse) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.details = details;
  }
}

export interface ComplianceGateway {
  fetchPolicies: () => Promise<PolicyResponse[]>;
  fetchClaimHistory: () => Promise<ClaimEvaluationResponse[]>;
  evaluateClaim: (payload: ClaimEvaluationRequest) => Promise<ClaimEvaluationResponse>;
  evaluateBatch: (file: File) => Promise<BatchEvaluationResponse>;
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    let errorBody: ApiErrorResponse | undefined;
    try {
      errorBody = (await response.json()) as ApiErrorResponse;
    } catch {
      errorBody = undefined;
    }
    const message = errorBody?.message || `Request failed with status ${response.status}`;
    throw new ApiClientError(message, response.status, errorBody);
  }
  return (await response.json()) as T;
}

export const httpComplianceGateway: ComplianceGateway = {
  async fetchPolicies() {
    const response = await fetch('/api/policies');
    return parseResponse<PolicyResponse[]>(response);
  },

  async fetchClaimHistory() {
    const response = await fetch('/api/claims/history');
    return parseResponse<ClaimEvaluationResponse[]>(response);
  },

  async evaluateClaim(payload) {
    const response = await fetch('/api/claims/evaluate', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(payload),
    });
    return parseResponse<ClaimEvaluationResponse>(response);
  },

  async evaluateBatch(file) {
    const formData = new FormData();
    formData.append('file', file);

    const response = await fetch('/api/claims/evaluate-batch', {
      method: 'POST',
      body: formData,
    });
    return parseResponse<BatchEvaluationResponse>(response);
  },
};

const ComplianceGatewayContext = createContext<ComplianceGateway>(httpComplianceGateway);

export function ComplianceDataProvider({
  gateway = httpComplianceGateway,
  children,
}: {
  gateway?: ComplianceGateway;
  children: ReactNode;
}) {
  return (
    <ComplianceGatewayContext.Provider value={gateway}>
      {children}
    </ComplianceGatewayContext.Provider>
  );
}

function useComplianceGateway(): ComplianceGateway {
  return useContext(ComplianceGatewayContext);
}

export function usePolicies() {
  const gateway = useComplianceGateway();
  return useQuery({
    queryKey: COMPLIANCE_QUERY_KEYS.policies,
    queryFn: () => gateway.fetchPolicies(),
  });
}

export function useEvaluationHistory() {
  const gateway = useComplianceGateway();
  return useQuery({
    queryKey: COMPLIANCE_QUERY_KEYS.history,
    queryFn: () => gateway.fetchClaimHistory(),
  });
}

export function useEvaluateClaim() {
  const gateway = useComplianceGateway();
  const queryClient = useQueryClient();

  return useMutation<ClaimEvaluationResponse, Error, ClaimEvaluationRequest>({
    mutationFn: (payload) => gateway.evaluateClaim(payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: COMPLIANCE_QUERY_KEYS.history });
    },
  });
}

export function useEvaluateBatch() {
  const gateway = useComplianceGateway();
  const queryClient = useQueryClient();

  return useMutation<BatchEvaluationResponse, Error, File>({
    mutationFn: (file) => gateway.evaluateBatch(file),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: COMPLIANCE_QUERY_KEYS.history });
    },
  });
}
