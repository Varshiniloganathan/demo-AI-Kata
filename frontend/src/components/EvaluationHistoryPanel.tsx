import { useState } from 'react';
import { AlertCircle, History, RefreshCw, Search } from 'lucide-react';
import { useEvaluationHistory } from '@/data/complianceData';
import { StatusBadge } from '@/components/StatusBadge';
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
import { formatCurrency, formatTimestamp } from '@/lib/format';
import type { ComplianceStatus } from '@/types/compliance';

type StatusFilter = 'All' | ComplianceStatus;

export function EvaluationHistoryPanel() {
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('All');
  const [searchQuery, setSearchQuery] = useState('');

  const { data, isLoading, isError, error, refetch, isFetching } = useEvaluationHistory();

  const records = data ?? [];
  const filteredRecords = records.filter((row) => {
    const matchesStatus = statusFilter === 'All' || row.compliance_status === statusFilter;
    const q = searchQuery.trim().toLowerCase();
    const matchesQuery =
      !q ||
      row.policy_id.toLowerCase().includes(q) ||
      row.claim_type.toLowerCase().includes(q) ||
      row.reason.toLowerCase().includes(q) ||
      (row.batch_id ?? '').toLowerCase().includes(q);
    return matchesStatus && matchesQuery;
  });

  return (
    <Card>
      <CardHeader className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <CardTitle className="flex items-center gap-2">
            <History className="h-5 w-5 text-primary" aria-hidden="true" />
            <span>Evaluation History</span>
          </CardTitle>
          <CardDescription>
            Persisted single and batch evaluations ordered newest-first.
          </CardDescription>
        </div>
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={() => void refetch()}
          disabled={isFetching}
        >
          <RefreshCw
            className={`h-4 w-4 ${isFetching ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
          <span>Refresh</span>
        </Button>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="relative w-full sm:w-64">
            <Search
              className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground"
              aria-hidden="true"
            />
            <Input
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search policy, type, reason..."
              aria-label="Search evaluation history"
              className="h-9 pl-8"
            />
          </div>
          <div className="flex flex-wrap gap-2">
            {(['All', 'Compliant', 'Non-Compliant', 'Needs Manual Review'] as const).map(
              (status) => (
                <Button
                  key={status}
                  type="button"
                  size="sm"
                  variant={statusFilter === status ? 'default' : 'outline'}
                  onClick={() => setStatusFilter(status)}
                >
                  {status}
                </Button>
              )
            )}
          </div>
        </div>

        {isError && (
          <Alert variant="destructive">
            <AlertCircle className="h-4 w-4" />
            <AlertTitle>Unable to load history</AlertTitle>
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}

        <div className="rounded-md border">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>ID</TableHead>
                <TableHead>Source</TableHead>
                <TableHead>Policy ID</TableHead>
                <TableHead>Claim Type</TableHead>
                <TableHead>Amount</TableHead>
                <TableHead>Incident Date</TableHead>
                <TableHead>Status</TableHead>
                <TableHead>Payable Amount</TableHead>
                <TableHead>Reason</TableHead>
                <TableHead>Evaluated At</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {isLoading ? (
                <TableRow>
                  <TableCell colSpan={10} className="h-24 text-center text-muted-foreground">
                    Loading evaluation history...
                  </TableCell>
                </TableRow>
              ) : filteredRecords.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={10} className="h-24 text-center text-muted-foreground">
                    No evaluation records found.
                  </TableCell>
                </TableRow>
              ) : (
                filteredRecords.map((row) => (
                  <TableRow key={row.id}>
                    <TableCell className="font-mono text-xs">#{row.id}</TableCell>
                    <TableCell>
                      {row.batch_id ? (
                        <Badge variant="secondary" title={row.batch_id}>
                          Batch
                        </Badge>
                      ) : (
                        <Badge variant="outline">Single</Badge>
                      )}
                    </TableCell>
                    <TableCell className="font-medium">{row.policy_id || '—'}</TableCell>
                    <TableCell>{row.claim_type || '—'}</TableCell>
                    <TableCell>{row.amount || '—'}</TableCell>
                    <TableCell>{row.incident_date || '—'}</TableCell>
                    <TableCell>
                      <StatusBadge status={row.compliance_status} />
                    </TableCell>
                    <TableCell className="font-semibold">
                      {row.compliance_status === 'Compliant'
                        ? formatCurrency(row.payable_amount)
                        : '—'}
                    </TableCell>
                    <TableCell className="max-w-xs text-muted-foreground">{row.reason}</TableCell>
                    <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                      {formatTimestamp(row.evaluated_at)}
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
