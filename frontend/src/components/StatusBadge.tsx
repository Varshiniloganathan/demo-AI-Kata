import { AlertTriangle, CheckCircle2, XCircle } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import type { ComplianceStatus } from '@/types/compliance';

interface StatusBadgeProps {
  status: ComplianceStatus;
}

export function StatusBadge({ status }: StatusBadgeProps) {
  if (status === 'Compliant') {
    return (
      <Badge variant="compliant" className="gap-1.5">
        <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
        <span>Compliant</span>
      </Badge>
    );
  }

  if (status === 'Non-Compliant') {
    return (
      <Badge variant="nonCompliant" className="gap-1.5">
        <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
        <span>Non-Compliant</span>
      </Badge>
    );
  }

  return (
    <Badge variant="manualReview" className="gap-1.5">
      <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
      <span>Needs Manual Review</span>
    </Badge>
  );
}
