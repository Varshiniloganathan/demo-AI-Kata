import { useState } from 'react';
import { AlertCircle, ArrowUpRight, Search, ShieldCheck } from 'lucide-react';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { formatCurrency } from '@/lib/format';
import type { PolicyResponse } from '@/types/compliance';

interface ReferencePoliciesPanelProps {
  policies: PolicyResponse[];
  isLoading: boolean;
  isError: boolean;
  errorMessage?: string;
  onSelectPolicy: (policyId: string) => void;
}

export function ReferencePoliciesPanel({
  policies,
  isLoading,
  isError,
  errorMessage,
  onSelectPolicy,
}: ReferencePoliciesPanelProps) {
  const [searchQuery, setSearchQuery] = useState('');

  const filteredPolicies = policies.filter((policy) => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) {
      return true;
    }
    return (
      policy.policy_id.toLowerCase().includes(q) ||
      policy.covered_types.some((t) => t.toLowerCase().includes(q))
    );
  });

  return (
    <Card>
      <CardHeader className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <CardTitle className="flex items-center gap-2">
            <ShieldCheck className="h-5 w-5 text-primary" aria-hidden="true" />
            <span>Loaded Reference Policies</span>
          </CardTitle>
          <CardDescription>
            Read-only policy terms loaded at startup from sample_policies.csv.
          </CardDescription>
        </div>
        <div className="relative w-full sm:w-64">
          <Search
            className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground"
            aria-hidden="true"
          />
          <Input
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Filter by policy ID or type..."
            aria-label="Filter reference policies"
            className="h-9 pl-8"
          />
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        {isError && (
          <Alert variant="destructive">
            <AlertCircle className="h-4 w-4" />
            <AlertTitle>Unable to load policies</AlertTitle>
            <AlertDescription>{errorMessage}</AlertDescription>
          </Alert>
        )}

        <div className="rounded-md border">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Policy ID</TableHead>
                <TableHead>Effective Period</TableHead>
                <TableHead>Covered Claim Types &amp; Terms</TableHead>
                <TableHead className="text-right">Action</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isLoading ? (
                <TableRow>
                  <TableCell colSpan={4} className="h-24 text-center text-muted-foreground">
                    Loading reference policies...
                  </TableCell>
                </TableRow>
              ) : filteredPolicies.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={4} className="h-24 text-center text-muted-foreground">
                    No policies match your filter.
                  </TableCell>
                </TableRow>
              ) : (
                filteredPolicies.map((policy) => (
                  <TableRow key={policy.policy_id}>
                    <TableCell className="font-semibold">{policy.policy_id}</TableCell>
                    <TableCell className="whitespace-nowrap text-sm">
                      {policy.effective_date} to {policy.expiration_date}
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-wrap gap-2">
                        {policy.covered_types.map((type) => {
                          const terms = policy.coverages[type];
                          return (
                            <div
                              key={type}
                              className="flex items-center gap-2 rounded-md border bg-muted/40 px-2.5 py-1 text-xs"
                            >
                              <Badge variant="secondary">{type}</Badge>
                              {terms && (
                                <span className="text-muted-foreground">
                                  Limit {formatCurrency(terms.coverage_limit)} · Deductible{' '}
                                  {formatCurrency(terms.deductible)}
                                </span>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => onSelectPolicy(policy.policy_id)}
                      >
                        <span>Use in Form</span>
                        <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                      </Button>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </div>
      </CardContent>
    </Card>
  );
}
