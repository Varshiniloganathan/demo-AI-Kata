import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '@/App';
import type {
  BatchEvaluationResponse,
  ClaimEvaluationResponse,
  PolicyResponse,
} from '@/types/compliance';

const MOCK_POLICIES: PolicyResponse[] = [
  {
    policy_id: 'POL-1001',
    effective_date: '2024-01-01',
    expiration_date: '2025-12-31',
    covered_types: ['Auto', 'Property'],
    coverages: {
      Auto: { coverage_limit: 50000, deductible: 500 },
      Property: { coverage_limit: 100000, deductible: 1000 },
    },
  },
];

function renderApp() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  );
}

describe('Insurance Claims Policy Compliance Checker', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    fetchMock.mockReset();
  });

  it('evaluates a compliant single claim and displays payable_amount', async () => {
    const user = userEvent.setup();
    const evaluationResponse: ClaimEvaluationResponse = {
      id: 1,
      batch_id: null,
      policy_id: 'POL-1001',
      claim_type: 'Auto',
      amount: '60000',
      incident_date: '2024-06-15',
      compliance_status: 'Compliant',
      reason: 'Payable amount capped at policy limit',
      payable_amount: 49500,
      evaluated_at: '2026-12-22T18:15:33.123Z',
    };

    fetchMock.mockImplementation(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === '/api/policies') {
        return new Response(JSON.stringify(MOCK_POLICIES), { status: 200 });
      }
      if (url === '/api/claims/evaluate') {
        return new Response(JSON.stringify(evaluationResponse), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    renderApp();

    await user.type(screen.getByLabelText('Policy ID'), 'POL-1001');
    await user.type(screen.getByLabelText('Claim Type'), 'Auto');
    await user.type(screen.getByLabelText('Claim Amount (USD)'), '60000');
    await user.type(screen.getByLabelText('Incident Date (YYYY-MM-DD)'), '2024-06-15');
    await user.click(screen.getByRole('button', { name: /Evaluate Claim/i }));

    expect(await screen.findByText('Payable amount capped at policy limit')).toBeInTheDocument();
    expect(screen.getByText('Compliant')).toBeInTheDocument();
    expect(screen.getByTestId('payable-amount')).toHaveTextContent('$49,500.00');
  });

  it('allows blank/invalid single claim submission for BR1 and omits payable_amount', async () => {
    const user = userEvent.setup();
    const manualReviewResponse: ClaimEvaluationResponse = {
      id: 2,
      batch_id: null,
      policy_id: '',
      claim_type: '',
      amount: 'abc',
      incident_date: '',
      compliance_status: 'Needs Manual Review',
      reason: 'Incomplete or invalid claim data.',
      payable_amount: null,
      evaluated_at: '2026-12-22T18:16:00.000Z',
    };

    fetchMock.mockImplementation(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === '/api/policies') {
        return new Response(JSON.stringify(MOCK_POLICIES), { status: 200 });
      }
      if (url === '/api/claims/evaluate') {
        return new Response(JSON.stringify(manualReviewResponse), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    renderApp();

    await user.type(screen.getByLabelText('Claim Amount (USD)'), 'abc');
    await user.click(screen.getByRole('button', { name: /Evaluate Claim/i }));

    expect(await screen.findByText('Incomplete or invalid claim data.')).toBeInTheDocument();
    expect(screen.getByText('Needs Manual Review')).toBeInTheDocument();
    expect(screen.queryByTestId('payable-amount')).not.toBeInTheDocument();
  });

  it('uploads a batch CSV and renders summary counts and row outcomes', async () => {
    const user = userEvent.setup();
    const batchResponse: BatchEvaluationResponse = {
      batch_id: '550e8400-e29b-41d4-a716-446655440000',
      total_claims: 2,
      compliant_count: 1,
      non_compliant_count: 1,
      needs_manual_review_count: 0,
      results: [
        {
          id: 10,
          batch_id: '550e8400-e29b-41d4-a716-446655440000',
          policy_id: 'POL-1001',
          claim_type: 'Auto',
          amount: '60000',
          incident_date: '2024-06-15',
          compliance_status: 'Compliant',
          reason: 'Payable amount capped at policy limit',
          payable_amount: 49500,
          evaluated_at: '2026-12-22T18:20:00.000Z',
        },
        {
          id: 11,
          batch_id: '550e8400-e29b-41d4-a716-446655440000',
          policy_id: 'POL-1003',
          claim_type: 'Auto',
          amount: '15000',
          incident_date: '2024-08-10',
          compliance_status: 'Non-Compliant',
          reason: "Incident occurred outside the policy's coverage period.",
          payable_amount: null,
          evaluated_at: '2026-12-22T18:20:00.000Z',
        },
      ],
    };

    fetchMock.mockImplementation(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === '/api/policies') {
        return new Response(JSON.stringify(MOCK_POLICIES), { status: 200 });
      }
      if (url === '/api/claims/evaluate-batch') {
        return new Response(JSON.stringify(batchResponse), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    renderApp();

    await user.click(screen.getByRole('tab', { name: /Batch CSV/i }));

    const file = new File(
      ['policy_id,claim_type,amount,incident_date\nPOL-1001,Auto,60000,2024-06-15\n'],
      'claims.csv',
      { type: 'text/csv' }
    );

    const fileInput = screen.getByLabelText('Upload claims CSV file');
    await user.upload(fileInput, file);
    await user.click(screen.getByRole('button', { name: /Evaluate Batch/i }));

    await waitFor(() => {
      expect(screen.getByTestId('batch-total')).toHaveTextContent('2');
    });
    expect(screen.getByTestId('batch-compliant')).toHaveTextContent('1');
    expect(screen.getByTestId('batch-non-compliant')).toHaveTextContent('1');
    expect(screen.getByTestId('batch-manual-review')).toHaveTextContent('0');
    expect(screen.getByText('Payable amount capped at policy limit')).toBeInTheDocument();
    expect(
      screen.getByText("Incident occurred outside the policy's coverage period.")
    ).toBeInTheDocument();
  });

  it('displays loaded reference policies and lets user prefill single claim form', async () => {
    const user = userEvent.setup();

    fetchMock.mockImplementation(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === '/api/policies') {
        return new Response(JSON.stringify(MOCK_POLICIES), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    renderApp();

    await user.click(screen.getByRole('tab', { name: /Reference Policies/i }));
    expect(await screen.findByText('POL-1001')).toBeInTheDocument();
    expect(screen.getByText('2024-01-01 to 2025-12-31')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Use in Form/i }));
    expect(screen.getByLabelText('Policy ID')).toHaveValue('POL-1001');
  });
});
