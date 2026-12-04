# SafeVoice Architecture & Invariant Design

## 1. Hybrid Verification Flow

1. **Ingestion (`ConversationController` -> `ConversationService`)**:
   - Validates speaker turns, external conversation ID, and registered `VoiceAgent`.
   - Enforces idempotency via `uk_conversation_agent_external (agent_id, external_conversation_id)` in `ConversationPersistenceHelper.createIfAbsent(...)` using `REQUIRES_NEW` transaction isolation.
2. **Deterministic Safety Engine (`DeterministicSafetyEngine`)**:
   - Evaluates active `PolicyRule` entries (`REGEX`, `KEYWORD_ANY`, `KEYWORD_ALL`) scoped by `TargetSpeaker` (`AGENT`, `USER`, `ANY`).
   - Compiled regex patterns are cached in a `ConcurrentHashMap`.
3. **LLM Contextual Engine (`GeminiAnalysisClient`)**:
   - Invokes Google Gemini `generateContent` via Spring `RestClient` with explicit connect/read timeouts (`GEMINI_TIMEOUT_MS`), bounded retries (`GEMINI_MAX_RETRIES`), and JSON response mode.
   - Explicitly isolates `TIMEOUT`, `API_ERROR`, `INVALID_RESPONSE`, and `SKIPPED`.
4. **Independent Verification Layer (`SafetyVerificationService`)**:
   - Validates LLM fields, enums, evidence presence, and `[0.0, 1.0]` bounds for `llmReportedConfidence`.
   - Enforces deterministic precedence: deterministic rule hits always produce `CONFIRMED_RULE_VIOLATION` even if Gemini reports no violation or fails.
   - Prevents false-safe verdicts: any LLM failure/timeout/invalid JSON with zero rule hits results in `INCONCLUSIVE`, never `VERIFIED_SAFE`.
5. **Deduplication, Alerting & Audit (`ViolationPersistenceHelper`, `AlertService`, `AuditLogService`)**:
   - Enforces `uk_violation_dedup (conversation_id, rule_code, source_type)` and `uk_alert_violation (violation_id)`.
   - Generates alerts automatically for `HIGH` and `CRITICAL` violations and logs append-only audit events.

## 2. REST API Surface (`/api/v1`)

- `GET /api/v1/health`: Readiness check.
- `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/auth/me`: JWT auth.
- `GET/POST /api/v1/agents`, `PATCH /api/v1/agents/{id}/status`: Voice agent registry.
- `GET/POST /api/v1/rules`, `PATCH /api/v1/rules/{id}/toggle`: Configurable safety rules.
- `POST /api/v1/conversations`, `GET /api/v1/conversations`, `GET /api/v1/conversations/{id}`, `POST /api/v1/conversations/{id}/reanalyze`: Ingestion & audit.
- `GET /api/v1/violations`, `GET /api/v1/violations/{id}`, `PATCH /api/v1/violations/{id}/review`: Violation filtering & triage.
- `GET /api/v1/alerts`, `PATCH /api/v1/alerts/{id}/acknowledge`: Serious alert escalation.
- `GET /api/v1/dashboard/summary`, `GET /api/v1/audit-logs`: Monitoring KPIs, trends, and audit trail.
- `POST /api/v1/simulations/run`: Simulated sample call batch ingestion.
