Insurance Claims Policy Compliance Checker
Context

Before a claim can be paid out, someone has to check whether it falls within the terms of the insurance policy. Your task is to build an application that checks a claim against its policy and produces a clear compliance decision.

Objective

Build a working application that takes a claim and looks up its associated policy to determine whether the claim complies with the policy terms.

Functional Requirements

Accept a claim (claim type, amount, incident date, and the policy ID it's filed against) as input.
Look up the matching policy from the provided policy data.
Determine one of three outcomes: Compliant, Non-Compliant (with a specific reason), or Needs Manual Review.
Required checks: data completeness, whether the incident date falls within the policy's effective period, whether the policy covers that claim type, and whether the claim amount is within the coverage limit (accounting for the deductible).
If the claim references a policy ID that doesn't exist in the data, route it to Needs Manual Review.
Business Rules

Inputs: a claim (claim_type, amount, incident_date, policy_id) submitted at runtime, checked against the provided policy reference data (sample_policies.csv).

Output: compliance_status (Compliant / Non-Compliant / Needs Manual Review), a reason, and — only when Compliant — a payable_amount.

Data Completeness If any required claim field (claim_type, amount, incident_date, policy_id) is missing, blank, or invalid (amount not a positive number, incident_date not a valid date) → Needs Manual Review, reason: "Incomplete or invalid claim data."
Policy Lookup If policy_id does not match any record in the policy data → Needs Manual Review, reason: "Policy not found."
Policy Period If incident_date falls before the policy's effective_date or after its expiration_date → Non-Compliant, reason: "Incident occurred outside the policy's coverage period."
Coverage Type If claim_type is not listed in the policy's covered_types → Non-Compliant, reason: "Policy does not cover this claim type."
Payable Amount (only reached if BR1–BR4 all pass) Calculate: payable_amount = max(0, min(claim.amount, coverage_limit_for_type) - deductible_for_type). Result is Compliant regardless of the payable amount — including when it's 0 (claim amount doesn't exceed the deductible) or capped below the claim amount (claim exceeds the coverage limit). In both cases, state the payable amount and the reason plainly (e.g., "Payable amount capped at policy limit" or "No payout due — claim amount does not exceed deductible").
Quality Expectations

Build this the way you would for a system that will actually run in production — handle missing or malformed data gracefully, and don't silently assume a default when something is unclear or unavailable.

Deliverables

A working application with a clear entry point (CLI, simple UI, or API) and reasonable code organization.
A short design note explaining your approach, key decisions, and any known limitations.
Constraints

Build this using an AI coding assistant / GenAI tool through prompting — direct and review the tool's output rather than hand-writing the solution yourself.
Submit your complete application and notes to your assigned Git repository by the end of the session. Commit as you go rather than pushing everything at the end.
Policies File

sample_policies.csv

Example 1 — Compliant, with payout capped at policy limit

Input:

policy_id: POL-1001 claim_type: Auto amount: 60000 incident_date: 2024-06-15
Walkthrough: POL-1001 exists, covers Auto;Property, is active 2024-01-01 to 2025-12-31 (incident date falls inside), claim_type Auto is covered. Coverage_limit_auto = 50000, deductible_auto = 500. Since claim amount (60000) exceeds the limit (50000), payable is capped at the limit first, then the deductible is subtracted: min(60000, 50000) − 500 = 49500.

Expected Output:

compliance_status: Compliant reason: Payable amount capped at policy limit payable_amount: 49500
Example 2 — Non-Compliant, incident outside policy period

Input:

policy_id: POL-1003 claim_type: Auto amount: 15000 incident_date: 2024-08-10
Walkthrough: POL-1003 exists and covers Auto, but its coverage period is 2023-06-01 to 2024-06-01. The incident date (2024-08-10) falls after expiration, so it fails BR3 before coverage type or amount are even checked.

Expected Output:

compliance_status: Non-Compliant reason: Incident occurred outside the policy's coverage period. payable_amount: (not applicable)