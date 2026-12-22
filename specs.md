# Insurance Claims Policy Compliance Checker — Specification (`specs.md`)

Generated from [INITIAL_SPEC.md](file:///C:/Users/Keerthi/Desktop/demo/INITIAL_SPEC.md) and architectural/product clarification.

---

## 1. Problem Statement

Before an insurance claim can be paid out, claims handlers need to verify whether the claim complies with the terms of its associated policy. Manually cross-referencing policy effective dates, covered claim types, coverage limits, and deductibles is error-prone and slow, especially when handling incomplete submissions or large batches of claims.

## 2. Solution

Build a full-stack **Insurance Claims Policy Compliance Checker** using **Java 21 + Spring Boot 3 (Maven)** for the backend and **React + TypeScript (Vite)** for the frontend. Users can:
1. Submit a single claim (`policy_id`, `claim_type`, `amount`, `incident_date`) and immediately receive a compliance decision (`Compliant`, `Non-Compliant`, or `Needs Manual Review`), a plain-language reason, and a calculated `payable_amount` when compliant.
2. Upload a batch CSV of claims to evaluate multiple claims at once and inspect per-row outcomes and summary counts.
3. View previously evaluated claims stored in a SQLite database and browse loaded reference policies.

---

## 3. Gaps & Ambiguities Found in `INITIAL_SPEC.md`

The following gaps were identified in `INITIAL_SPEC.md`. Resolved decisions are marked **Resolved**; remaining items requiring confirmation or explicit defaults are marked **Assumption / Open Gap**.

| # | Gap / Ambiguity | Status | Decision / Proposed Default |
|---|---|---|---|
| 1 | **Missing `sample_policies.csv` in workspace** | **Resolved** | Added `backend/src/main/resources/sample_policies.csv` with `policy_id`, `effective_date`, `expiration_date`, `covered_types` (semicolon-delimited, e.g., `Auto;Property`), and per-type columns (`coverage_limit_<type>`, `deductible_<type>`), including `POL-1001` through `POL-1004` matching Examples 1 & 2. |
| 2 | **BR1 vs. UI/API Input Validation** | **Resolved** | UI and API must **allow submitting incomplete or invalid claim fields** (blank fields, non-numeric/non-positive amount, invalid date strings) rather than blocking with HTML5 or HTTP `400` validation errors, so BR1 can evaluate them and return `Needs Manual Review` (`"Incomplete or invalid claim data."`). |
| 3 | **Persistence & History** | **Resolved** | Load `sample_policies.csv` in-memory on application startup. Persist evaluated claim records (single and batch) in a **SQLite database** for claim history viewing. |
| 4 | **Single vs. Batch Input & Policy Selection UX** | **Resolved** | Support both a **single-claim form** (`policy_id`, `claim_type`, `amount`, `incident_date`)—with free-text/combobox `policy_id` so unknown IDs can trigger BR2—and **batch CSV claim upload/evaluation**. |
| 5 | **Tech Stack & Repo Layout** | **Resolved** | Separate `backend/` (Java 21, Spring Boot 3, Maven) and `frontend/` (React, TypeScript, Vite) directories. |
| 6 | **Date Boundary Inclusivity & Format** | **Assumption** | `effective_date` and `expiration_date` are **inclusive** (`effective_date <= incident_date <= expiration_date`). Dates use strict ISO-8601 `YYYY-MM-DD` format (`LocalDate`). Future incident dates within an active policy period are allowed unless otherwise specified. |
| 7 | **Normal Compliant Reason Text** | **Assumption** | `INITIAL_SPEC.md` specifies `"Payable amount capped at policy limit"` (capped) and `"No payout due — claim amount does not exceed deductible"` (zero payout), but does not state the reason when `0 < claim.amount <= coverage_limit` and `payable_amount > 0`. Default: `"Claim complies with policy terms."` |
| 8 | **Numeric Precision & Currency** | **Assumption** | Use `BigDecimal` for `amount`, `coverage_limit`, `deductible`, and `payable_amount` to avoid floating-point rounding errors. Reject `NaN`, `Infinity`, `<= 0`, or non-numeric strings in BR1. |
| 9 | **Case Sensitivity & Whitespace** | **Assumption** | Trim leading/trailing whitespace on all string inputs. Match `policy_id` and `claim_type` **case-insensitively** against policy records (e.g., `auto` matches `Auto`, `pol-1001` matches `POL-1001`). |
| 10 | **Malformed Policy CSV Rows** | **Assumption** | On startup, validate `sample_policies.csv`. If a policy row has missing/invalid dates or missing limit/deductible for a declared `covered_type`, log an explicit error and fail fast on startup (or mark policy invalid so claims against it route to `Needs Manual Review` rather than silently defaulting to `0`). |
| 11 | **Batch CSV Header & Row Errors** | **Assumption** | Batch claim CSV expects headers `policy_id,claim_type,amount,incident_date`. Missing columns in a row or malformed row values route that row to `Needs Manual Review` via BR1 rather than aborting the entire batch. |

---

## 4. Domain Model

- **Policy** (loaded read-only from `sample_policies.csv`):
  - `policyId` (`String`)
  - `effectiveDate` (`LocalDate`)
  - `expirationDate` (`LocalDate`)
  - `coveredTypes` (`Set<String>`)
  - `coveragesByType` (`Map<String, CoverageTerms>` where `CoverageTerms` has `coverageLimit: BigDecimal` and `deductible: BigDecimal`)
- **ClaimEvaluationRequest** (raw input DTO):
  - `policyId` (`String`, nullable/blank allowed for BR1)
  - `claimType` (`String`, nullable/blank allowed for BR1)
  - `amount` (`String` or raw JSON scalar parsed safely so non-numeric/empty values trigger BR1 instead of HTTP 400)
  - `incidentDate` (`String`, nullable/blank allowed for BR1)
- **ComplianceStatus** (enum):
  - `COMPLIANT` (`"Compliant"`)
  - `NON_COMPLIANT` (`"Non-Compliant"`)
  - `NEEDS_MANUAL_REVIEW` (`"Needs Manual Review"`)
- **ClaimEvaluationResult / History Record** (persisted in SQLite):
  - `id` (`UUID` or `Long`)
  - `batchId` (`UUID`, nullable — populated for batch CSV uploads)
  - `policyId`, `claimType`, `rawAmount`, `incidentDate` (original submitted values)
  - `complianceStatus` (`ComplianceStatus`)
  - `reason` (`String`)
  - `payableAmount` (`BigDecimal`, nullable — populated **only** when `COMPLIANT`)
  - `evaluatedAt` (`Instant`)

---

## 5. User Stories

1. As a claims handler, I want to enter a single claim (`policy_id`, `claim_type`, `amount`, `incident_date`) in a web form, so that I can check its policy compliance immediately.
2. As a claims handler, I want to submit a claim even if some fields are blank or malformed, so that the system routes it to `Needs Manual Review` with `"Incomplete or invalid claim data."` per BR1.
3. As a claims handler, I want to type an arbitrary `policy_id` (not just select from existing ones), so that unknown policy IDs are routed to `Needs Manual Review` with `"Policy not found."` per BR2.
4. As a claims handler, I want claims with an `incident_date` before `effective_date` or after `expiration_date` to be marked `Non-Compliant` with `"Incident occurred outside the policy's coverage period."` per BR3.
5. As a claims handler, I want claims whose `claim_type` is not in the policy's `covered_types` to be marked `Non-Compliant` with `"Policy does not cover this claim type."` per BR4.
6. As a claims handler, I want compliant claims to compute `payable_amount = max(0, min(amount, coverage_limit_for_type) - deductible_for_type)`, so that limits and deductibles are applied accurately.
7. As a claims handler, I want compliant claims that exceed the coverage limit to show `payable_amount` capped at `limit - deductible` and reason `"Payable amount capped at policy limit"`, so the payout adjustment is transparent.
8. As a claims handler, I want compliant claims at or below the deductible to show `payable_amount = 0` and reason `"No payout due — claim amount does not exceed deductible"`, so zero-payout compliance is clear.
9. As a claims handler, I want `payable_amount` to be omitted (`null` / not applicable) whenever status is `Non-Compliant` or `Needs Manual Review`, so no payout is implied for non-compliant claims.
10. As a claims handler, I want to upload a CSV file containing multiple claims, so that I can evaluate a batch of claims in one operation.
11. As a claims handler, I want to see a summary of batch results (total, Compliant, Non-Compliant, Needs Manual Review) alongside each row's decision, so I can triage exceptions quickly.
12. As a claims handler, I want evaluated claims saved to an evaluation history list, so that I can review past compliance decisions during the session.
13. As a claims handler, I want to view the loaded reference policies (IDs, effective/expiration dates, covered types, limits, deductibles), so that I can verify policy terms when investigating a decision.

---

## 6. Business Rules (Strict Short-Circuit Order)

Rules evaluate sequentially; the first failing rule terminates evaluation:

1. **BR1 — Data Completeness**:
   - Check `policy_id` (non-blank), `claim_type` (non-blank), `amount` (valid finite number `> 0`), `incident_date` (valid `YYYY-MM-DD` date).
   - Failure → `Needs Manual Review`, reason: `"Incomplete or invalid claim data."`, `payable_amount: null`.
2. **BR2 — Policy Lookup**:
   - Look up `policy_id` in loaded policy data.
   - Not found → `Needs Manual Review`, reason: `"Policy not found."`, `payable_amount: null`.
3. **BR3 — Policy Period**:
   - Check `policy.effectiveDate <= incident_date <= policy.expirationDate`.
   - Outside range → `Non-Compliant`, reason: `"Incident occurred outside the policy's coverage period."`, `payable_amount: null`.
4. **BR4 — Coverage Type**:
   - Check `claim_type` is present in `policy.coveredTypes`.
   - Not covered → `Non-Compliant`, reason: `"Policy does not cover this claim type."`, `payable_amount: null`.
5. **BR5 — Payable Amount**:
   - Compute `cappedAmount = min(claim.amount, coverage_limit_for_type)`.
   - Compute `payableAmount = max(0, cappedAmount - deductible_for_type)`.
   - Status is always `Compliant`:
     - If `payableAmount == 0`: reason `"No payout due — claim amount does not exceed deductible"`.
     - Else if `claim.amount > coverage_limit_for_type`: reason `"Payable amount capped at policy limit"`.
     - Else: reason `"Claim complies with policy terms."`.

---

## 7. Implementation Decisions

### Repository Structure
- `backend/` — Java 21, Spring Boot 3, Maven (`pom.xml`)
- `frontend/` — React, TypeScript, Vite, React hooks form, tanstack query(`package.json`)
- `DESIGN.md` (or section in `README.md`) — Short design note covering approach, key decisions, and known limitations (required deliverable).

### Backend Architecture (`backend/`)
- **Policy Repository / Loader**: Loads `sample_policies.csv` at startup using a CSV parser (e.g., Apache Commons CSV) into an immutable in-memory map keyed by normalized `policy_id`. Fails fast or flags malformed policy rows explicitly without silent defaults.
- **Compliance Engine Service**: Pure, stateless domain service implementing BR1–BR5 in strict order using `BigDecimal` and `LocalDate`.
- **Persistence (SQLite)**: Spring Data JPA + SQLite database storing `ClaimEvaluationEntity` records for all single and batch evaluations.
- **REST API Contracts** (JSON, CORS configured for `http://localhost:5173`):
  - **`POST /api/claims/evaluate`** — Evaluates a single claim, persists the result in SQLite, and returns `200 OK` with `ClaimEvaluationResponse`. Never rejects malformed BR1 fields with HTTP 400; only returns `400 Bad Request` on unreadable/invalid JSON syntax.
    - Request JSON:
      ```json
      {
        "policy_id": "POL-1001",
        "claim_type": "Auto",
        "amount": 60000,
        "incident_date": "2024-06-15"
      }
      ```
      (`amount` accepts either a JSON number or a string so invalid values like `"abc"` or `""` reach BR1.)
    - Response JSON (`200 OK`):
      ```json
      {
        "id": 1,
        "batch_id": null,
        "policy_id": "POL-1001",
        "claim_type": "Auto",
        "amount": "60000",
        "incident_date": "2024-06-15",
        "compliance_status": "Compliant",
        "reason": "Payable amount capped at policy limit",
        "payable_amount": 49500,
        "evaluated_at": "2026-12-22T18:15:33.123Z"
      }
      ```
      (`payable_amount` is `null` whenever `compliance_status` is `"Non-Compliant"` or `"Needs Manual Review"`.)
  - **`POST /api/claims/evaluate-batch`** — Accepts `multipart/form-data` with part `file` (CSV with headers `policy_id,claim_type,amount,incident_date`). Evaluates every row through BR1–BR5, persists all rows with a shared `batch_id`, and returns `200 OK` with `BatchEvaluationResponse`. Returns `400 Bad Request` (`ApiErrorResponse`) only if `file` is missing, empty, unreadable, or lacks required CSV headers.
    - Response JSON (`200 OK`):
      ```json
      {
        "batch_id": "550e8400-e29b-41d4-a716-446655440000",
        "total_claims": 2,
        "compliant_count": 1,
        "non_compliant_count": 1,
        "needs_manual_review_count": 0,
        "results": [ /* array of ClaimEvaluationResponse */ ]
      }
      ```
  - **`GET /api/claims/history`** — Returns `200 OK` with `ClaimEvaluationResponse[]` ordered newest-first (`evaluated_at DESC, id DESC`).
  - **`GET /api/policies`** — Returns `200 OK` with `PolicyResponse[]` for all loaded reference policies:
    ```json
    [
      {
        "policy_id": "POL-1001",
        "effective_date": "2024-01-01",
        "expiration_date": "2025-12-31",
        "covered_types": ["Auto", "Property"],
        "coverages": {
          "Auto": { "coverage_limit": 50000, "deductible": 500 },
          "Property": { "coverage_limit": 100000, "deductible": 1000 }
        }
      }
    ]
    ```
  - **Error Payload (`400 Bad Request`)**:
    ```json
    {
      "status": 400,
      "error": "Bad Request",
      "message": "Uploaded CSV file is missing or empty.",
      "timestamp": "2026-12-22T18:15:33.123Z"
    }
    ```

### Frontend Architecture (`frontend/`)
- **Single-Claim Evaluation Form**:
  - Inputs for `policy_id` (text input with datalist/suggestions from `/api/policies` so both valid and unknown IDs can be entered), `claim_type` (text/combobox), `amount` (text input so invalid numbers can be submitted to test BR1), and `incident_date` (text/date input allowing invalid/blank submission).
  - Clear result card displaying status badge (`Compliant` / `Non-Compliant` / `Needs Manual Review`), `reason`, and `payable_amount` (shown only when `Compliant`).
- **Batch CSV Uploader**:
  - File picker / drag-and-drop for `.csv` claim files, displaying summary counts and a filterable/scrollable table of per-row outcomes.
- **Evaluation History & Reference Policies**:
  - Tab or section displaying persisted SQLite evaluation history and loaded policies.

---

## 8. Testing Decisions

Tests must verify **external behavior and business contracts**, not internal implementation details:

- **Backend Unit & Service Tests (JUnit 5)**:
  - Compliance Engine tests covering BR1 (missing/blank fields, negative/zero/non-numeric amount, invalid date), BR2 (unknown policy), BR3 (before effective, after expiration, exact boundary dates), BR4 (uncovered type), BR5 (normal payout, capped payout, zero payout at/below deductible, exact limit boundary).
  - CSV Policy Loader tests for valid parsing, semicolon-separated `covered_types`, and malformed policy rows.
- **Backend API Integration Tests (`@SpringBootTest` / `MockMvc`)**:
  - `POST /api/claims/evaluate` verifying Example 1 (`POL-1001`, Auto, `60000`, `2024-06-15` → `Compliant`, `49500`), Example 2 (`POL-1003`, Auto, `15000`, `2024-08-10` → `Non-Compliant`), and BR1 malformed inputs returning HTTP 200 with `Needs Manual Review`.
  - `POST /api/claims/evaluate-batch` verifying multi-row CSV upload, partial BR1 row failures, and SQLite persistence via `GET /api/claims/history`.
- **Frontend Tests (Vitest + React Testing Library)**:
  - Submitting single claim form (including blank/invalid inputs) and rendering status, reason, and conditional `payable_amount`.
  - Uploading a batch CSV and rendering summary counts and row results.

---

## 9. Out of Scope

- User authentication, role-based access control, or multi-tenancy.
- Editing, creating, or deleting policies via the UI/API.
- External database provisioning (e.g., production PostgreSQL) or distributed caching.
- Claim payout disbursement workflows or third-party integrations.

---

## 10. Further Notes

- **Immediate Next Step**: Obtain or create `sample_policies.csv` (including at least `POL-1001` and `POL-1003` from Examples 1 & 2) so the exact CSV column headers are verified against the loader before implementation.
- Remember to commit incrementally to Git and include the short design note deliverable alongside the application.
