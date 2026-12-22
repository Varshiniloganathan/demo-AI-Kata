# AGENTS.md

Instructions for AI coding agents working in this repository (**Insurance Claims Policy Compliance Checker**).

## Repository Overview

- `INITIAL_SPEC.md` — Original problem statement, business rules (BR1–BR5), and worked examples.
- `specs.md` — Authoritative architecture, domain model, business rules, and REST API contract. Keep `specs.md` updated whenever API contracts or business rules change.
- `backend/` — Java 21 + Spring Boot 3.4.1 + Maven backend (`com.insurance.compliance`), using H2 in-memory persistence and Apache Commons CSV.
- `frontend/` — React 18 + TypeScript + Vite frontend (`Vitest` + React Testing Library configured).

## Build, Run, and Test Commands

### Backend (`backend/`)
- Run all unit and integration tests:
  ```powershell
  cd backend
  mvn test
  ```
- Run the Spring Boot server (port `8080`, H2 console at `/h2-console`):
  ```powershell
  cd backend
  mvn spring-boot:run
  ```

### Frontend (`frontend/`)
- Install dependencies:
  ```powershell
  cd frontend
  npm install
  ```
- Start Vite dev server (port `5173`, allowed by backend CORS):
  ```powershell
  cd frontend
  npm run dev
  ```
- Typecheck and build:
  ```powershell
  cd frontend
  npm run build
  ```
- Run frontend tests:
  ```powershell
  cd frontend
  npm test
  ```

## Architecture & Key Conventions

### Backend (`backend/src/main/java/com/insurance/compliance/`)
- **Startup policy loading** (`service/PolicyRepository.java`): Loads `classpath:sample_policies.csv` into an immutable in-memory map keyed by lowercase `policy_id`. Fails fast on startup if required headers, dates, or per-type `coverage_limit_<type>` / `deductible_<type>` columns are missing or invalid.
- **Compliance engine** (`service/ComplianceEngineService.java`): Pure, stateless service evaluating **BR1–BR5 in strict short-circuit order**:
  1. **BR1 — Data Completeness**: Non-blank `policy_id` and `claim_type`, finite positive `amount` (`BigDecimal > 0`), valid ISO-8601 `YYYY-MM-DD` `incident_date` → else `Needs Manual Review` (`"Incomplete or invalid claim data."`, `payable_amount: null`).
  2. **BR2 — Policy Lookup**: Case-insensitive `policy_id` lookup → else `Needs Manual Review` (`"Policy not found."`, `payable_amount: null`).
  3. **BR3 — Policy Period**: Inclusive `effective_date <= incident_date <= expiration_date` → else `Non-Compliant` (`"Incident occurred outside the policy's coverage period."`, `payable_amount: null`).
  4. **BR4 — Coverage Type**: Case-insensitive `claim_type` lookup → else `Non-Compliant` (`"Policy does not cover this claim type."`, `payable_amount: null`).
  5. **BR5 — Payable Amount**: `max(0, min(amount, coverage_limit) - deductible)` → `Compliant` with exact reason (`"No payout due — claim amount does not exceed deductible"`, `"Payable amount capped at policy limit"`, or `"Claim complies with policy terms."`).
- **API & Validation Boundary**:
  - `POST /api/claims/evaluate` must **not** reject malformed or blank claim fields with HTTP `400`; `ClaimEvaluationRequest.amount` uses `JsonNode` so invalid scalars/strings flow into BR1 and return HTTP `200` with `Needs Manual Review`. Only invalid JSON syntax returns HTTP `400`.
  - `POST /api/claims/evaluate-batch` accepts `multipart/form-data` (`file`), returns HTTP `400` (`GlobalExceptionHandler`) only when the file is missing, empty, unreadable, or missing required CSV headers (`policy_id,claim_type,amount,incident_date`). Row-level errors route to BR1.
  - `GET /api/claims/history` returns persisted `ClaimEvaluationEntity` records ordered newest-first (`evaluated_at DESC, id DESC`).
  - `GET /api/policies` returns loaded reference policies.
- **JSON Naming**: All API request/response DTOs use `snake_case` via `@JsonProperty` (`policy_id`, `claim_type`, `amount`, `incident_date`, `compliance_status`, `payable_amount`, `batch_id`, `evaluated_at`).

## Working Guidelines

- Use `BigDecimal` for all monetary calculations and `LocalDate` for dates; never use floating-point types for currency.
- Preserve BR1–BR5 exact reason strings and `payable_amount: null` behavior for non-compliant / manual-review outcomes.
- Keep `specs.md` in sync if endpoints, DTO fields, or business rules change.
- Test external behavior and business contracts (unit tests for loader/engine, `MockMvc` integration tests for endpoints, Vitest/RTL for UI).
