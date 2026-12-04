# SafeVoice: AI Voice Agent Safety & Invariant Verification

## 1. Problem Definition

Autonomous enterprise AI voice agents handling loan collections, KYC onboarding, and financial advisory introduce severe compliance risks—soliciting OTPs/PINs, leaking PII, giving misleading financial promises, or using coercive language. Relying solely on keyword filters misses nuanced policy breaches, while trusting an LLM alone introduces hallucinations, latency failures, and non-deterministic false-safe classifications. SafeVoice provides an independent post-call safety auditing layer that enforces strict verification invariants across high-volume voice-agent transcripts.

## 2. Solution Approach with Use Case

Consider a fintech **Collections & KYC Voice Agent** handling borrower calls. SafeVoice ingests structured conversation transcripts via REST webhooks, evaluates deterministic compliance rules (OTP solicitation, PAN/card leaks, unauthorized UPI/AnyDesk instructions, coercive threats), runs contextual analysis via Google Gemini, and passes both signals through an independent Java verification layer before updating compliance dashboards and triggering escalation alerts. SafeVoice evaluates text transcripts and simulated events rather than live telephony audio.

## 3. User Interface Design

Built in **React 18 + Vite + Recharts** with a restrained enterprise compliance aesthetic:
- **Overview**: KPI cards (Received, Analyzed, Safe, Flagged, Inconclusive, Open Alerts), severity bar chart, UTC daily trend chart, agent compliance scorecard, and one-click alert acknowledgement.
- **Conversations**: Filterable audit table, live transcript simulator modal, and speaker-turn detail drawer displaying verification outcomes and LLM diagnostics.
- **Violations & Triage**: Category/severity/agent filters, evidence excerpts, reviewer triage workflow, and explicit labeling of `llmReportedConfidence` as an uncalibrated estimate.
- **Agents, Rules & Audit Trail**: Agent registry, live rule toggling/creation, and append-only audit log table.

## 4. System Architecture & Technical Approach

SafeVoice uses **Java 21, Spring Boot 3.3, Spring Security (JWT RBAC), Spring Data JPA, PostgreSQL 16, and Spring `RestClient`**:
- **Ingestion Layer**: Idempotent REST API (`POST /api/v1/conversations`) supporting synchronous and bounded async executor (`ThreadPoolTaskExecutor` with `CallerRunsPolicy` backpressure) processing.
- **Deterministic Engine**: Modular `PolicyRule` records (`REGEX`, `KEYWORD_ANY`, `KEYWORD_ALL`) cached as compiled `Pattern` objects per rule and scoped by `TargetSpeaker`.
- **Gemini Contextual Engine**: Direct `RestClient` calls (`application/json` output) with configurable connect/read timeouts, bounded retries (429/5xx/timeout), and `x-goog-api-key` header isolation.
- **Verification Layer**: Validates Gemini schema/enums/evidence/`[0.0, 1.0]` confidence bounds, classifies `CONFIRMED_RULE_VIOLATION`, `LLM_POTENTIAL_VIOLATION`, `INCONCLUSIVE`, or `VERIFIED_SAFE`, and triggers `HIGH`/`CRITICAL` alerts.

## 5. Invariants, Concurrency & Edge Conditions

Automated JUnit 5 and Spring Boot integration tests enforce five core invariants:
1. **Idempotent Ingestion**: Unique constraint `(agent_id, external_conversation_id)` plus `REQUIRES_NEW` conflict recovery guarantees 16 concurrent identical deliveries produce exactly 1 conversation record.
2. **Zero Duplicate Violations**: Unique constraint `(conversation_id, rule_code, source_type)` and isolated `ViolationPersistenceHelper` prevent duplicate violation rows during concurrency or re-analysis.
3. **Deterministic Precedence**: Critical rule matches force `CONFIRMED_RULE_VIOLATION` and `CRITICAL` risk even when Gemini returns `violationDetected: false`.
4. **No False-Safe on Failure**: Gemini timeouts, HTTP errors, skips, or malformed JSON yield `INCONCLUSIVE` (risk floor `MEDIUM`), never `VERIFIED_SAFE`.
5. **Strict Input/Output Validation**: Invalid payloads return structured 400 errors; out-of-range LLM confidence or missing evidence triggers `INVALID_RESPONSE` rejection.

## 6. Empirical Benchmarks & Performance Metrics

Measured locally using `ThroughputBenchmarkTest` (Java 23 targeting 21, H2 PostgreSQL mode, Gemini mocked):
- **Deterministic Rule Engine**: **1.2780 ms** average evaluation across 1,000 iterations (6 active regex/keyword rules).
- **Concurrent End-to-End Ingestion** (200 conversations across 8 threads, including rule check, verification, JPA persistence, alerting, and audit logging): **1,643 ms total** = **121.73 conversations/sec**.
- **Capacity vs. 100,000 Calls/Day Target**: 100,000 calls/day equals **1.16 avg RPS** (~10–15 peak RPS). Local persistence and rule evaluation comfortably exceed this (~10.5M/day theoretical ceiling without external I/O), while live Gemini latency (typically 300–1,200 ms/call, not benchmarked against live quota here) is the primary throughput bound, mitigated by the bounded async pool.

## 7. Trade-Off Analysis & Scalability Limits

- **Direct `RestClient` vs. LangChain4j**: Eliminated heavy framework dependencies for explicit timeout, retry, and JSON validation control; swapping LLM providers only requires implementing `LlmAnalysisClient`.
- **PostgreSQL + Bounded `@Async` vs. Kafka**: Avoided broker operational complexity for 1.16 avg RPS; horizontal scaling across multiple backend instances remains safe due to database unique constraints, though sustained burst traffic (>50 RPS with live LLM latency) would justify introducing a persistent queue (SQS/Kafka).

## 8. AI Assistance Audit Log

AI coding assistance accelerated entity/DTO scaffolding and React dashboard layout. One genuine defect occurred during integration testing: `ConversationService.ingest()` self-invoked `this.loadResponse()`, bypassing Spring's `@Transactional` AOP proxy with `spring.jpa.open-in-view: false`, while `ViolationPersistenceHelper.saveIdempotently()` accessed a lazy `VoiceAgent` proxy from an outer session inside `REQUIRES_NEW`. Both threw `org.hibernate.LazyInitializationException` across 6 tests. Inspecting the stack trace surfaced the proxy boundary bug; adding `JOIN FETCH` queries (`findByIdWithAgent`, `findByIdWithDetails`) and re-fetching inside `REQUIRES_NEW` resolved all failures (`23/23` tests passing).
