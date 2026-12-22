import { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import {
  AlertCircle,
  Calculator,
  CheckCircle2,
  ClipboardList,
  Eraser,
  Loader2,
} from 'lucide-react';
import { useEvaluateClaim } from '@/data/complianceData';
import { StatusBadge } from '@/components/StatusBadge';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { formatCurrency, formatTimestamp } from '@/lib/format';
import type {
  ClaimEvaluationRequest,
  PolicyResponse,
} from '@/types/compliance';

interface SingleClaimFormProps {
  policies: PolicyResponse[];
  prefilledPolicyId?: string;
}

interface PresetScenario {
  label: string;
  values: ClaimEvaluationRequest;
}

const PRESET_SCENARIOS: PresetScenario[] = [
  {
    label: 'Capped Payout (POL-1001)',
    values: {
      policy_id: 'POL-1001',
      claim_type: 'Auto',
      amount: '60000',
      incident_date: '2024-06-15',
    },
  },
  {
    label: 'Expired Policy (POL-1003)',
    values: {
      policy_id: 'POL-1003',
      claim_type: 'Auto',
      amount: '15000',
      incident_date: '2024-08-10',
    },
  },
  {
    label: 'Unknown Policy (BR2)',
    values: {
      policy_id: 'POL-9999',
      claim_type: 'Auto',
      amount: '5000',
      incident_date: '2024-06-15',
    },
  },
  {
    label: 'Invalid Data (BR1)',
    values: {
      policy_id: 'POL-1001',
      claim_type: 'Auto',
      amount: 'abc',
      incident_date: 'not-a-date',
    },
  },
];

export function SingleClaimForm({ policies, prefilledPolicyId }: SingleClaimFormProps) {
  const { register, handleSubmit, reset, setValue, watch } = useForm<ClaimEvaluationRequest>({
    defaultValues: {
      policy_id: '',
      claim_type: '',
      amount: '',
      incident_date: '',
    },
  });

  useEffect(() => {
    if (prefilledPolicyId) {
      setValue('policy_id', prefilledPolicyId);
    }
  }, [prefilledPolicyId, setValue]);

  const currentPolicyId = watch('policy_id');
  const matchedPolicy = policies.find(
    (p) => p.policy_id.toLowerCase() === currentPolicyId.trim().toLowerCase()
  );

  const claimTypeSuggestions = matchedPolicy
    ? matchedPolicy.covered_types
    : ['Auto', 'Property', 'Liability', 'Medical'];

  const mutation = useEvaluateClaim();

  const onSubmit = (data: ClaimEvaluationRequest) => {
    mutation.mutate(data);
  };

  const applyPreset = (values: ClaimEvaluationRequest) => {
    reset(values);
    mutation.reset();
  };

  const handleClear = () => {
    reset({
      policy_id: '',
      claim_type: '',
      amount: '',
      incident_date: '',
    });
    mutation.reset();
  };

  const result = mutation.data;

  return (
    <div className="grid gap-6 lg:grid-cols-12">
      <Card className="lg:col-span-7">
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <ClipboardList className="h-5 w-5 text-primary" aria-hidden="true" />
            <span>Submit Single Claim</span>
          </CardTitle>
          <CardDescription>
            Enter claim details to evaluate compliance rules BR1–BR5. Blank or invalid values are
            accepted so BR1 manual-review routing can be verified.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          <div className="space-y-2">
            <span className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              Quick Test Scenarios
            </span>
            <div className="flex flex-wrap gap-2">
              {PRESET_SCENARIOS.map((preset) => (
                <Button
                  key={preset.label}
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => applyPreset(preset.values)}
                >
                  {preset.label}
                </Button>
              ))}
            </div>
          </div>

          <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="policy_id">Policy ID</Label>
                <Input
                  id="policy_id"
                  list="policy-id-options"
                  placeholder="e.g. POL-1001"
                  autoComplete="off"
                  {...register('policy_id')}
                />
                <datalist id="policy-id-options">
                  {policies.map((policy) => (
                    <option key={policy.policy_id} value={policy.policy_id}>
                      {policy.effective_date} to {policy.expiration_date}
                    </option>
                  ))}
                </datalist>
                {matchedPolicy ? (
                  <p className="text-xs text-muted-foreground">
                    Active period: {matchedPolicy.effective_date} to {matchedPolicy.expiration_date}{' '}
                    ({matchedPolicy.covered_types.join(', ')})
                  </p>
                ) : (
                  <p className="text-xs text-muted-foreground">
                    Choose a loaded policy or type any ID to test BR2 lookup.
                  </p>
                )}
              </div>

              <div className="space-y-2">
                <Label htmlFor="claim_type">Claim Type</Label>
                <Input
                  id="claim_type"
                  list="claim-type-options"
                  placeholder="e.g. Auto, Property"
                  autoComplete="off"
                  {...register('claim_type')}
                />
                <datalist id="claim-type-options">
                  {claimTypeSuggestions.map((type) => (
                    <option key={type} value={type} />
                  ))}
                </datalist>
                <p className="text-xs text-muted-foreground">
                  Case-insensitive match against policy covered types.
                </p>
              </div>

              <div className="space-y-2">
                <Label htmlFor="amount">Claim Amount (USD)</Label>
                <Input
                  id="amount"
                  type="text"
                  inputMode="decimal"
                  placeholder="e.g. 60000"
                  autoComplete="off"
                  {...register('amount')}
                />
                <p className="text-xs text-muted-foreground">
                  Must be a positive number; invalid values route to BR1.
                </p>
              </div>

              <div className="space-y-2">
                <Label htmlFor="incident_date">Incident Date (YYYY-MM-DD)</Label>
                <Input
                  id="incident_date"
                  type="text"
                  placeholder="e.g. 2024-06-15"
                  autoComplete="off"
                  {...register('incident_date')}
                />
                <p className="text-xs text-muted-foreground">
                  ISO-8601 date checked inclusively against policy dates.
                </p>
              </div>
            </div>

            {mutation.isError && (
              <Alert variant="destructive">
                <AlertCircle className="h-4 w-4" />
                <AlertTitle>Evaluation Request Failed</AlertTitle>
                <AlertDescription>{mutation.error.message}</AlertDescription>
              </Alert>
            )}

            <div className="flex flex-wrap items-center gap-3 pt-2">
              <Button type="submit" disabled={mutation.isPending}>
                {mutation.isPending ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    <span>Evaluating...</span>
                  </>
                ) : (
                  <>
                    <Calculator className="h-4 w-4" aria-hidden="true" />
                    <span>Evaluate Claim</span>
                  </>
                )}
              </Button>
              <Button type="button" variant="outline" onClick={handleClear}>
                <Eraser className="h-4 w-4" aria-hidden="true" />
                <span>Clear</span>
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      <Card className="lg:col-span-5">
        <CardHeader>
          <CardTitle>Compliance Decision</CardTitle>
          <CardDescription>
            Result from the stateless BR1–BR5 compliance engine.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {!result ? (
            <div className="flex min-h-[260px] flex-col items-center justify-center rounded-lg border border-dashed bg-muted/40 p-6 text-center">
              <CheckCircle2
                className="mb-3 h-8 w-8 text-muted-foreground"
                aria-hidden="true"
              />
              <p className="text-sm font-medium text-foreground">No claim evaluated yet</p>
              <p className="mt-1 max-w-xs text-xs text-muted-foreground">
                Submit the form or pick a quick test scenario to inspect the compliance status and
                payable amount.
              </p>
            </div>
          ) : (
            <div className="space-y-5" aria-live="polite">
              <div className="flex items-center justify-between border-b pb-4">
                <div>
                  <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Status
                  </p>
                  <div className="mt-1.5">
                    <StatusBadge status={result.compliance_status} />
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
                    Record ID
                  </p>
                  <p className="mt-1 font-mono text-sm font-semibold">#{result.id}</p>
                </div>
              </div>

              {result.compliance_status === 'Compliant' && result.payable_amount !== null && (
                <div className="rounded-lg border border-emerald-300 bg-emerald-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wider text-emerald-800">
                    Payable Amount
                  </p>
                  <p
                    className="mt-1 text-3xl font-bold tracking-tight text-emerald-950"
                    data-testid="payable-amount"
                  >
                    {formatCurrency(result.payable_amount)}
                  </p>
                </div>
              )}

              <div className="space-y-1.5">
                <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Decision Reason
                </p>
                <p className="rounded-md border bg-muted/40 p-3 text-sm font-medium text-foreground">
                  {result.reason}
                </p>
              </div>

              <dl className="grid grid-cols-2 gap-3 rounded-lg border p-3 text-sm">
                <div>
                  <dt className="text-xs text-muted-foreground">Policy ID</dt>
                  <dd className="font-medium">{result.policy_id || '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-muted-foreground">Claim Type</dt>
                  <dd className="font-medium">{result.claim_type || '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-muted-foreground">Submitted Amount</dt>
                  <dd className="font-medium">{result.amount || '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-muted-foreground">Incident Date</dt>
                  <dd className="font-medium">{result.incident_date || '—'}</dd>
                </div>
              </dl>

              <p className="text-xs text-muted-foreground">
                Evaluated at {formatTimestamp(result.evaluated_at)}
              </p>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
