import { useState } from 'react';
import { ClipboardCheck, FileSpreadsheet, History, Shield, ShieldCheck } from 'lucide-react';
import { usePolicies } from '@/data/complianceData';
import { BatchUploadPanel } from '@/components/BatchUploadPanel';
import { EvaluationHistoryPanel } from '@/components/EvaluationHistoryPanel';
import { ReferencePoliciesPanel } from '@/components/ReferencePoliciesPanel';
import { SingleClaimForm } from '@/components/SingleClaimForm';
import { Badge } from '@/components/ui/badge';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';

type ActiveTab = 'single' | 'batch' | 'history' | 'policies';

export default function App() {
  const [activeTab, setActiveTab] = useState<ActiveTab>('single');
  const [prefilledPolicyId, setPrefilledPolicyId] = useState<string | undefined>(undefined);

  const policiesQuery = usePolicies();

  const policies = policiesQuery.data ?? [];

  const handleSelectPolicy = (policyId: string) => {
    setPrefilledPolicyId(policyId);
    setActiveTab('single');
  };

  return (
    <div className="min-h-screen bg-background text-foreground">
      <header className="border-b bg-card">
        <div className="mx-auto flex max-w-6xl flex-col gap-3 px-4 py-5 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-primary text-primary-foreground">
              <Shield className="h-5 w-5" aria-hidden="true" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight">
                Insurance Claims Policy Compliance Checker
              </h1>
              <p className="text-sm text-muted-foreground">
                Verify claims against policy dates, covered types, limits, and deductibles (BR1–BR5).
              </p>
            </div>
          </div>
          <Badge variant="outline" className="w-fit gap-1.5 px-3 py-1 text-xs">
            <ShieldCheck className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
            <span>{policies.length} Reference Policies Loaded</span>
          </Badge>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-4 py-6 sm:px-6">
        <Tabs value={activeTab} onValueChange={(value) => setActiveTab(value as ActiveTab)}>
          <TabsList className="grid w-full grid-cols-2 gap-1 sm:inline-flex sm:w-auto">
            <TabsTrigger value="single">
              <ClipboardCheck className="h-4 w-4" aria-hidden="true" />
              <span>Single Claim</span>
            </TabsTrigger>
            <TabsTrigger value="batch">
              <FileSpreadsheet className="h-4 w-4" aria-hidden="true" />
              <span>Batch CSV</span>
            </TabsTrigger>
            <TabsTrigger value="history">
              <History className="h-4 w-4" aria-hidden="true" />
              <span>History</span>
            </TabsTrigger>
            <TabsTrigger value="policies">
              <ShieldCheck className="h-4 w-4" aria-hidden="true" />
              <span>Reference Policies</span>
            </TabsTrigger>
          </TabsList>

          <TabsContent value="single">
            <SingleClaimForm policies={policies} prefilledPolicyId={prefilledPolicyId} />
          </TabsContent>

          <TabsContent value="batch">
            <BatchUploadPanel />
          </TabsContent>

          <TabsContent value="history">
            <EvaluationHistoryPanel />
          </TabsContent>

          <TabsContent value="policies">
            <ReferencePoliciesPanel
              policies={policies}
              isLoading={policiesQuery.isLoading}
              isError={policiesQuery.isError}
              errorMessage={policiesQuery.error?.message}
              onSelectPolicy={handleSelectPolicy}
            />
          </TabsContent>
        </Tabs>
      </main>
    </div>
  );
}
