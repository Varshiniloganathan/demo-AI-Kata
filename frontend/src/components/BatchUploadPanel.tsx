import { useRef, useState } from 'react';
import {
  AlertCircle,
  Download,
  FileSpreadsheet,
  Loader2,
  Search,
  Upload,
} from 'lucide-react';
import { useEvaluateBatch } from '@/data/complianceData';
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
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { formatCurrency } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { ComplianceStatus } from '@/types/compliance';

const SAMPLE_CSV = [
  'policy_id,claim_type,amount,incident_date',
  'POL-1001,Auto,60000,2024-06-15',
  'POL-1001,Property,12000,2024-07-01',
  'POL-1003,Auto,15000,2024-08-10',
  'POL-9999,Auto,4000,2024-06-15',
  'POL-1002,Medical,bad-amount,2024-05-10',
].join('\n');

type StatusFilter = 'All' | ComplianceStatus;

export function BatchUploadPanel() {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('All');
  const [searchQuery, setSearchQuery] = useState('');

  const mutation = useEvaluateBatch();

  const handleFileSelected = (file: File | null) => {
    setSelectedFile(file);
    mutation.reset();
  };

  const handleUpload = () => {
    if (!selectedFile) {
      return;
    }
    mutation.mutate(selectedFile);
  };

  const handleDownloadSample = () => {
    const blob = new Blob([SAMPLE_CSV], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'sample_claims_batch.csv';
    link.click();
    URL.revokeObjectURL(url);
  };

  const batch = mutation.data;

  const filteredResults = (batch?.results ?? []).filter((row) => {
    const matchesStatus = statusFilter === 'All' || row.compliance_status === statusFilter;
    const q = searchQuery.trim().toLowerCase();
    const matchesQuery =
      !q ||
      row.policy_id.toLowerCase().includes(q) ||
      row.claim_type.toLowerCase().includes(q) ||
      row.reason.toLowerCase().includes(q);
    return matchesStatus && matchesQuery;
  });

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <CardTitle className="flex items-center gap-2">
              <FileSpreadsheet className="h-5 w-5 text-primary" aria-hidden="true" />
              <span>Batch CSV Claim Evaluation</span>
            </CardTitle>
            <CardDescription>
              Upload a CSV file with headers{' '}
              <code className="rounded bg-muted px-1.5 py-0.5 text-xs">
                policy_id,claim_type,amount,incident_date
              </code>
              .
            </CardDescription>
          </div>
          <Button type="button" variant="outline" size="sm" onClick={handleDownloadSample}>
            <Download className="h-4 w-4" aria-hidden="true" />
            <span>Download Sample CSV</span>
          </Button>
        </CardHeader>
        <CardContent className="space-y-4">
          <div
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragLeave={() => setIsDragging(false)}
            onDrop={(e) => {
              e.preventDefault();
              setIsDragging(false);
              const droppedFile = e.dataTransfer.files?.[0] ?? null;
              handleFileSelected(droppedFile);
            }}
            className={cn(
              'flex flex-col items-center justify-center rounded-lg border-2 border-dashed p-8 text-center transition-colors',
              isDragging ? 'border-primary bg-secondary/70' : 'border-border bg-muted/30'
            )}
          >
            <Upload className="mb-3 h-8 w-8 text-muted-foreground" aria-hidden="true" />
            <p className="text-sm font-medium text-foreground">
              {selectedFile ? selectedFile.name : 'Drag and drop a CSV file here'}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              {selectedFile
                ? `${(selectedFile.size / 1024).toFixed(1)} KB ready to evaluate`
                : 'Or choose a .csv file from your computer'}
            </p>
            <input
              ref={fileInputRef}
              type="file"
              accept=".csv,text/csv"
              aria-label="Upload claims CSV file"
              className="sr-only"
              onChange={(e) => handleFileSelected(e.target.files?.[0] ?? null)}
            />
            <div className="mt-4 flex flex-wrap gap-3">
              <Button
                type="button"
                variant="outline"
                onClick={() => fileInputRef.current?.click()}
              >
                Choose CSV File
              </Button>
              <Button
                type="button"
                disabled={!selectedFile || mutation.isPending}
                onClick={handleUpload}
              >
                {mutation.isPending ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    <span>Evaluating Batch...</span>
                  </>
                ) : (
                  <>
                    <Upload className="h-4 w-4" aria-hidden="true" />
                    <span>Evaluate Batch</span>
                  </>
                )}
              </Button>
            </div>
          </div>

          {mutation.isError && (
            <Alert variant="destructive">
              <AlertCircle className="h-4 w-4" />
              <AlertTitle>Batch Upload Error</AlertTitle>
              <AlertDescription>{mutation.error.message}</AlertDescription>
            </Alert>
          )}
        </CardContent>
      </Card>

      {batch && (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardContent className="p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
                  Total Claims
                </p>
                <p className="mt-1 text-2xl font-bold" data-testid="batch-total">
                  {batch.total_claims}
                </p>
              </CardContent>
            </Card>
            <Card className="border-emerald-300 bg-emerald-50">
              <CardContent className="p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-emerald-800">
                  Compliant
                </p>
                <p
                  className="mt-1 text-2xl font-bold text-emerald-950"
                  data-testid="batch-compliant"
                >
                  {batch.compliant_count}
                </p>
              </CardContent>
            </Card>
            <Card className="border-red-300 bg-red-50">
              <CardContent className="p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-red-800">
                  Non-Compliant
                </p>
                <p
                  className="mt-1 text-2xl font-bold text-red-950"
                  data-testid="batch-non-compliant"
                >
                  {batch.non_compliant_count}
                </p>
              </CardContent>
            </Card>
            <Card className="border-amber-300 bg-amber-50">
              <CardContent className="p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-amber-900">
                  Needs Manual Review
                </p>
                <p
                  className="mt-1 text-2xl font-bold text-amber-950"
                  data-testid="batch-manual-review"
                >
                  {batch.needs_manual_review_count}
                </p>
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle>Batch Results</CardTitle>
                <CardDescription>
                  Batch ID: <span className="font-mono text-xs">{batch.batch_id}</span>
                </CardDescription>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <div className="relative w-56">
                  <Search
                    className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground"
                    aria-hidden="true"
                  />
                  <Input
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Filter results..."
                    aria-label="Filter batch results"
                    className="h-9 pl-8"
                  />
                </div>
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
            </CardHeader>
            <CardContent>
              <div className="rounded-md border">
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Policy ID</TableHead>
                      <TableHead>Claim Type</TableHead>
                      <TableHead>Amount</TableHead>
                      <TableHead>Incident Date</TableHead>
                      <TableHead>Status</TableHead>
                      <TableHead>Payable Amount</TableHead>
                      <TableHead>Reason</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {filteredResults.length === 0 ? (
                      <TableRow>
                        <TableCell colSpan={7} className="h-24 text-center text-muted-foreground">
                          No matching rows in this batch.
                        </TableCell>
                      </TableRow>
                    ) : (
                      filteredResults.map((row) => (
                        <TableRow key={row.id}>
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
                          <TableCell className="max-w-xs text-muted-foreground">
                            {row.reason}
                          </TableCell>
                        </TableRow>
                      ))
                    )}
                  </TableBody>
                </Table>
              </div>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
}
