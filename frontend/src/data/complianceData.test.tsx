import type { ReactNode } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, renderHook, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  ApiClientError,
  ComplianceDataProvider,
  httpComplianceGateway,
  useEvaluateBatch,
  useEvaluateClaim,
  useEvaluationHistory,
  usePolicies,
  type ComplianceGateway,
} from '@/data/complianceData';
import type {
  BatchEvaluationResponse,
  ClaimEvaluationResponse,
  PolicyResponse,
} from '@/types/compliance';

function createWrapper(gateway?: ComplianceGateway) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
    },
  });

  return function Wrapper({ children }: { children: ReactNode }) {
    return (
      <QueryClientProvider client={queryClient}>
        <ComplianceDataProvider gateway={gateway}>{children}</ComplianceDataProvider>
      </QueryClientProvider>
    );
  };
}

describe('complianceData module', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('fetches policies and history through an injected gateway without fetch', async () => {
    const policies: PolicyResponse[] = [
      {
        policy_id: 'POL-1001',
        effective_date: '2024-01-01',
        expiration_date: '2025-12-31',
        covered_types: ['Auto'],
        coverages: { Auto: { coverage_limit: 50000, deductible: 500 } },
      },
    ];
    const history: ClaimEvaluationResponse[] = [];

    const gateway: ComplianceGateway = {
      fetchPolicies: vi.fn().mockResolvedValue(policies),
      fetchClaimHistory: vi.fn().mockImplementation(async () => [...history]),
      evaluateClaim: vi.fn(),
      evaluateBatch: vi.fn(),
    };

    const wrapper = createWrapper(gateway);
    const policiesHook = renderHook(() => usePolicies(), { wrapper });
    const historyHook = renderHook(() => useEvaluationHistory(), { wrapper });

    await waitFor(() => expect(policiesHook.result.current.isSuccess).toBe(true));
    await waitFor(() => expect(historyHook.result.current.isSuccess).toBe(true));

    expect(policiesHook.result.current.data).toEqual(policies);
    expect(historyHook.result.current.data).toEqual([]);
  });

  it('invalidates evaluation history after single claim and batch mutations', async () => {
    const history: ClaimEvaluationResponse[] = [];
    const singleResult: ClaimEvaluationResponse = {
      id: 1,
      batch_id: null,
      policy_id: 'POL-1001',
      claim_type: 'Auto',
      amount: '1000',
      incident_date: '2024-06-15',
      compliance_status: 'Compliant',
      reason: 'Claim complies with policy terms.',
      payable_amount: 500,
      evaluated_at: '2024-06-15T10:00:00Z',
    };
    const batchResult: BatchEvaluationResponse = {
      batch_id: 'batch-1',
      total_claims: 1,
      compliant_count: 1,
      non_compliant_count: 0,
      needs_manual_review_count: 0,
      results: [{ ...singleResult, id: 2, batch_id: 'batch-1' }],
    };

    const fetchClaimHistory = vi.fn().mockImplementation(async () => [...history]);
    const gateway: ComplianceGateway = {
      fetchPolicies: vi.fn().mockResolvedValue([]),
      fetchClaimHistory,
      evaluateClaim: vi.fn().mockImplementation(async () => {
        history.push(singleResult);
        return singleResult;
      }),
      evaluateBatch: vi.fn().mockImplementation(async () => {
        history.push(batchResult.results[0]);
        return batchResult;
      }),
    };

    const wrapper = createWrapper(gateway);
    const historyHook = renderHook(() => useEvaluationHistory(), { wrapper });
    const singleHook = renderHook(() => useEvaluateClaim(), { wrapper });
    const batchHook = renderHook(() => useEvaluateBatch(), { wrapper });

    await waitFor(() => expect(historyHook.result.current.isSuccess).toBe(true));
    expect(historyHook.result.current.data).toHaveLength(0);

    await act(async () => {
      await singleHook.result.current.mutateAsync({
        policy_id: 'POL-1001',
        claim_type: 'Auto',
        amount: '1000',
        incident_date: '2024-06-15',
      });
    });

    await waitFor(() => expect(historyHook.result.current.data).toHaveLength(1));

    await act(async () => {
      await batchHook.result.current.mutateAsync(
        new File(['policy_id,claim_type,amount,incident_date'], 'claims.csv', { type: 'text/csv' })
      );
    });

    await waitFor(() => expect(historyHook.result.current.data).toHaveLength(2));
    expect(fetchClaimHistory).toHaveBeenCalledTimes(3);
  });

  it('throws ApiClientError with structured message or status fallback in httpComplianceGateway', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            status: 400,
            error: 'Bad Request',
            message: 'Missing required CSV headers',
            timestamp: '2024-06-15T10:00:00Z',
          }),
          { status: 400, headers: { 'Content-Type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(new Response('Internal Server Error', { status: 500 }));

    vi.stubGlobal('fetch', fetchMock);

    await expect(
      httpComplianceGateway.evaluateBatch(new File([''], 'empty.csv', { type: 'text/csv' }))
    ).rejects.toMatchObject({
      name: 'ApiClientError',
      status: 400,
      message: 'Missing required CSV headers',
    });

    await expect(httpComplianceGateway.fetchPolicies()).rejects.toBeInstanceOf(ApiClientError);
  });
});
