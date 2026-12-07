# AI Video Factory — Stage-by-Stage Code Generation Prompts

**How to use:** Open IntelliJ, start a fresh Copilot Chat for each stage.
First paste the **Master Context** prompt (once per chat), then paste that
stage's prompt. Compile after every stage. Do the stages **in order**.

**Fixed stack (never change):** Java 21, Spring Boot 3.5, Spring AI 1.0,
PostgreSQL + Flyway, Kafka, Redis, MinIO, React + Next.js + TypeScript +
Tailwind + ShadCN (frontend stages). Base package: `com.subba.videofactory`.
Project name: `ai-video-factory`. Style: hexagonal architecture, constructor
injection, DTO records, no field injection, tests for every service.

---

## MASTER CONTEXT — paste first in every Copilot chat

```
You are generating code for "AI Video Factory", a multi-agent platform that
researches, scripts, generates, quality-checks, and publishes YouTube Shorts
and Instagram Reels automatically, with a human approval gate before publish.

Stack: Java 21, Spring Boot 3.5, Spring AI 1.0 (ChatClient), PostgreSQL,
Flyway, Kafka, Redis, MinIO. Base package com.subba.videofactory.
Multi-module Maven project, hexagonal architecture (domain / application /
infrastructure / api layers per module). Modules: auth, workflow, agent,
provider, upload, analytics, dashboard, common.

Rules for ALL generated code:
- Constructor injection only. DTOs are Java records.
- Every public service gets a JUnit 5 + Mockito test.
- Config via application.yml + environment variables, never hardcode secrets.
- Every agent implements the common Agent interface (name, execute, health).
- Publishing NEVER happens without an APPROVED approval record.
- All money amounts are BigDecimal; all API calls to AI providers record a
  CostRecord (provider, model, units, cost).
Generate complete, compilable code — no TODO placeholders.
```

---

## STAGE 1 — Architecture

```
Using the Master Context, generate the architecture documentation set as
Markdown files under /docs/architecture/:
1. system-overview.md — C4 context + container diagrams (Mermaid).
2. domain-model.md — DDD bounded contexts: Identity, Workflow, Agents,
   Providers, Content, Publishing, Analytics; aggregates and events.
3. hexagonal-modules.md — per-module ports/adapters breakdown.
4. agent-hierarchy.md — CEOAgent (supervisor) -> department agents ->
   worker agents; full list of 42 agents with one-line responsibility each.
5. workflow-diagram.md — Mermaid state diagram: topic -> research -> script
   -> visuals -> video -> validation -> APPROVAL (human) -> publish ->
   analytics -> learning. Include FAILED, RETRY, PAUSED_FOR_APPROVAL states.
6. deployment-diagram.md — Docker Compose services: app, postgres, kafka,
   redis, minio, prometheus, grafana; ports and volumes.
7. adr/ — three Architecture Decision Records: ADR-001 Kafka for agent
   events, ADR-002 hexagonal architecture, ADR-003 human approval gate.
```

**You should get:** 7 documentation files under `/docs/architecture/`.

---

## STAGE 2 — Backend Foundation

```
Using the Master Context, generate the multi-module Maven project skeleton:
- Parent pom.xml: Spring Boot 3.5, Java 21, Spring AI BOM, dependency
  management for Kafka, Redis, MinIO, Flyway, Testcontainers.
- Modules: common, auth, workflow, agent, provider, upload, analytics,
  dashboard — each with hexagonal package layout (domain, application,
  infrastructure, api) and an empty Spring Boot bootstrap class in the
  `app` module that component-scans all modules.
- common module: ApiResponse wrapper, GlobalExceptionHandler, BaseEntity
  (id, createdAt, updatedAt, version), PageResponse, ErrorCode enum.
- application.yml per profile (dev, prod) reading env vars.
- docker-compose.yml: postgres 16, kafka, redis, minio.
The project must compile: mvn clean install -DskipTests passes.
```

**You should get:** compilable skeleton, `docker-compose.yml`, common utilities.

---

## STAGE 2.5 — DevOps & CI/CD *(added in review)*

```
Generate:
1. Dockerfile (multi-stage: maven build -> JRE 21 runtime, non-root user).
2. .github/workflows/ci.yml — on push/PR: mvn verify, unit tests,
   Testcontainers integration tests, build Docker image.
3. .github/workflows/cd.yml — on tag: push image to GHCR.
4. .env.example listing every required environment variable with comments.
5. Makefile (or maven wrapper scripts) with targets: up, down, run, test.
```

**You should get:** Dockerfile, 2 workflow files, `.env.example`.

---

## STAGE 3 — Database

```
Using the Master Context, generate JPA entities + Flyway migrations
(V1..Vn, PostgreSQL dialect) for: User, Role, Workflow, WorkflowStep,
Agent (registry row), AgentExecution, Provider, ProviderCredential,
VideoProject, VideoScene, Asset, AssetVersion, AnalyticsSnapshot, Alert,
Checkpoint, Approval, CostRecord, CopyrightCheck, ContentCalendarItem,
ABTest, ABTestVariant, AgentMemory, Notification.
Rules: UUID primary keys, created_at/updated_at audit columns, optimistic
locking @Version, JSONB columns for agent payloads (with @JdbcTypeCode),
indexes on foreign keys + status columns, enums as VARCHAR + CHECK.
Generate Spring Data JPA repositories for each entity and one
Testcontainers integration test proving all migrations apply cleanly.
```

**You should get:** entities, repositories, Flyway SQL files, migration test.

---

## STAGE 4 — Security

```
Using the Master Context, generate the auth module:
- JWT access tokens (15 min) + rotating refresh tokens (httpOnly cookie),
  token blacklist in Redis on logout.
- OAuth2 login with Google (Spring Security OAuth2 client).
- RBAC: roles ADMIN, CREATOR, VIEWER; @PreAuthorize on all controllers;
  permission matrix documented in code.
- Audit logging: AuditLog entity + aspect that records who did what
  (login, approval, publish, config change) with IP and timestamp.
- API rate limiting (Bucket4j + Redis), CORS config from env var,
  password policy, BCrypt strength 12.
- Secrets: provider API keys encrypted at rest (AES-GCM, master key from
  env var) in ProviderCredential.
- Security tests: unauthenticated 401, wrong-role 403, refresh rotation.
```

**You should get:** full auth module with tests.

---

## STAGE 5 — Agent Framework

```
Using the Master Context, generate the agent module:
- Agent interface: String name(); AgentResult execute(AgentContext ctx);
  AgentHealth health();
- AgentContext: workflowId, projectId, input payload map, memory accessor,
  cost recorder, event publisher.
- AgentRegistry: discovers all Agent beans, stores Agent rows in DB,
  enable/disable an agent at runtime via REST.
- AgentExecutor: runs an agent with timeout, records AgentExecution
  (input, output, duration, cost, status), publishes lifecycle events.
- CEOAgent (supervisor): routes a VideoProject through departments in
  order RESEARCH -> SCRIPT -> VISUAL -> VIDEO -> VALIDATION -> PUBLISHING
  by emitting workflow commands; never does worker tasks itself.
- REST: GET /api/agents, GET /api/agents/{name}/health,
  POST /api/agents/{name}/enable|disable, GET /api/agents/executions.
- Actuator + Micrometer: per-agent execution count, duration, failure rate.
```

**You should get:** agent framework + CEOAgent + REST + metrics.

---

## STAGE 5.5 — Agent Memory *(added in review)*

```
Generate agent memory in the agent module:
- Short-term memory: per-workflow context stored in Redis (TTL 24h).
- Long-term memory: AgentMemory entity with pgvector embedding column;
  store facts like "Shiva videos: no nose ring, third eye soft golden
  light only" and channel rules.
- MemoryService: remember(key, text), recall(query, topK) using Spring AI
  EmbeddingModel + pgvector similarity search.
- Wire MemoryService into AgentContext so every agent can read/write it.
- Seed migration with the channel's standing rules as initial memories.
- Tests with Testcontainers (pgvector image).
```

**You should get:** MemoryService, pgvector migration, seeded channel rules.

---

## STAGE 6 — Workflow Engine

```
Using the Master Context, generate the workflow module:
- Workflow state machine (Spring StateMachine or explicit enum + guards):
  CREATED -> RESEARCHING -> SCRIPTING -> VISUALS -> VIDEO -> VALIDATING
  -> WAITING_APPROVAL -> PUBLISHING -> PUBLISHED -> ANALYSING -> DONE;
  FAILED and CANCELLED from any state.
- WorkflowOrchestratorAgent: consumes step results, advances state,
  dispatches the next agent via Kafka commands.
- Idempotency: every step execution carries an idempotency key; a repeated
  key returns the stored result instead of re-running (critical for
  publishing — never double-post).
- RetryManager: exponential backoff, max 3 attempts, per-step policy.
- CheckpointManager: saves a Checkpoint after every step; a crashed
  workflow resumes from the last checkpoint.
- REST: POST /api/workflows (start with topic), GET /api/workflows/{id},
  POST /api/workflows/{id}/cancel, GET /api/workflows/{id}/steps.
- Tests: full happy path with mocked agents, retry path, resume path.
```

**You should get:** orchestrator, state machine, retry + checkpoint, REST.

---

## STAGE 7 — Kafka

```
Generate Kafka infrastructure:
- Topics: workflow.commands, agent.tasks, agent.results, content.events,
  cost.events, publishing.events, analytics.events + DLQ topics
  (<topic>.DLQ) for each.
- Producers with a shared CloudEvents-style envelope (eventId, type,
  workflowId, timestamp, payload).
- Consumers: idempotent (dedupe by eventId in Redis), manual ack,
  retry with backoff then DLQ after 3 failures.
- DLQ admin REST: list DLQ messages, replay one, discard one.
- Kafka config via application.yml; Testcontainers Kafka integration test
  proving command -> result round trip and DLQ on poison message.
```

**You should get:** producers/consumers, DLQ handling + admin API, tests.

---

## STAGE 8 — Provider Layer + Cost Control

```
Using the Master Context, generate the provider module:
- ProviderAdapter interface: chat(prompt), image(prompt), video(prompt),
  embeddings(text); each returns result + usage (tokens/units).
- Adapters: GeminiAdapter (Spring AI Google GenAI), OpenAiAdapter
  (Spring AI OpenAI), ClaudeAdapter (Spring AI Anthropic), DeepSeekAdapter
  (OpenAI-compatible REST), OllamaAdapter (Spring AI Ollama, local/free).
- ProviderManagerAgent: picks provider by capability + health + cost;
  automatic FAILOVER to the next provider on error/rate-limit; per-provider
  quota tracking in Redis.
- CostControlAgent: records every call as CostRecord; daily budget cap
  (env var DAILY_BUDGET_USD); when the cap is hit it pauses all workflows
  and raises an Alert; REST: GET /api/costs/today, /api/costs/by-video/{id}.
- CredentialManagementAgent: CRUD for ProviderCredential (encrypted),
  key rotation, "test connection" endpoint per provider.
- Tests: failover on simulated 429, budget-cap pause.
```

**You should get:** 5 adapters, failover, cost tracking + budget guard.

---

## STAGE 9 — Research Agents

```
Using the Master Context and the Stage 5 Agent interface, generate in the
agent module (research package):
- TrendAnalysisAgent: takes a niche (e.g. "Telugu devotional Shorts"),
  uses the chat provider + web-search tool results stored in memory to
  output 10 trending topic candidates with scores.
- TopicSelectionAgent: ranks candidates by score, channel fit (reads
  AgentMemory channel rules) and past performance; picks ONE topic.
- ResearchAgent: produces a research brief (facts, angles, references)
  for the chosen topic as structured JSON.
- FactCheckAgent: verifies each factual claim in the brief; flags or
  removes unsupported claims; outputs a checked brief.
- ComplianceAgent: checks topic + brief against YouTube and Instagram
  policies (violence, misleading, reused content, kids safety); PASS/FAIL
  with reasons; FAIL stops the workflow.
- CopyrightCheckAgent (added): checks planned music/audio sources and
  content reuse risk BEFORE production; outputs CopyrightCheck record
  (source, licence, risk LOW/MEDIUM/HIGH); HIGH risk stops the workflow.
- ContentCalendarAgent (added): maintains ContentCalendarItem rows —
  weekly posting plan (e.g. Mon Shiva, Tue Hanuman rotation), assigns
  topics to dates, exposes today's plan via REST.
Each agent: unit tests with a mocked ProviderAdapter.
```

**You should get:** 7 research agents with tests.

---

## STAGE 10 — Script Agents

```
Generate in the agent module (script package):
- ScriptGenerationAgent: from a checked research brief, writes a timed
  script for a 10-second vertical Short AND a 3-minute long-form variant:
  beats with timestamps, on-screen text, dialogue. Dialogue language comes
  from the project config; Telugu dialogue MUST be in Telugu script.
- HookAgent (added): writes 5 candidate first-3-seconds hooks, scores
  each (curiosity, emotion, clarity), attaches the best one to the script.
- ScenePlanningAgent is Stage 11; here output a scene list (id, duration,
  narration line) inside the script JSON.
- SEOAgent: generates 5 title options (scored), description, hashtags.
- MetadataAgent: final title/description/tags (exactly 10 tags), category,
  language, made-for-kids flag, AI-generated-content disclosure flag.
All outputs are structured JSON validated against a schema; schema
failures retry once with the error fed back to the model.
```

**You should get:** script, hook, SEO and metadata agents with JSON schemas.

---

## STAGE 11 — Visual Agents

```
Generate in the agent module (visual package):
- ScenePlanningAgent: converts the script scene list into per-scene visual
  prompts (subject, costume, setting, camera, lighting, negatives:
  no text, no watermark, no nose ring on male deities).
- CharacterConsistencyAgent (added): holds a character sheet per project
  (reference image + description in AgentMemory); checks each generated
  image/clip against the sheet using the vision model; mismatch = regen
  (max 2 per scene).
- ImageGenerationAgent: generates scene images via ProviderAdapter.image
  with failover; saves to Asset Management (Stage 13) as Asset rows.
- ThumbnailGenerationAgent: picks the strongest frame/scene, composes a
  thumbnail (image + bold text overlay via Java Graphics2D or ImageMagick),
  outputs 3 variants for the ABTestAgent.
- Prompt-length rule for video prompts: 890–900 characters; the agent
  counts and pads/trims to range.
```

**You should get:** scene, consistency, image and thumbnail agents.

---

## STAGE 12 — Video Agents

```
Generate in the agent module (video package):
- VideoGenerationAgent: per-scene video via ProviderAdapter.video
  (Veo through Gemini first, failover per Stage 8); manual-upload fallback:
  if no video provider is configured, the workflow pauses and accepts an
  uploaded clip for the scene (this matches the Google Flow workflow).
- VoiceGenerationAgent: TTS via provider; stores voice Asset; supports a
  fixed narrator voice per channel from AgentMemory.
- MusicGenerationAgent: generates or selects a background track; stores
  the licence info for the CopyrightCheckAgent; music stays a continuous
  bed under the whole video (no silent gaps).
- SubtitleGenerationAgent: SRT from the script timings; burns subtitles
  optionally; also outputs a separate .srt Asset.
- CompositionService (FFmpeg via ProcessBuilder): stitches scene clips in
  order, mixes voice + music (loudness normalised to -16 LUFS, stereo),
  applies upscale/sharpen filter chain when configured, encodes H.264
  crf 17, vertical 1080x1920 output, faststart.
- ValidationAgent: extracts 3 frames + audio stats (ffprobe) from the
  final video; vision-model checks: character consistency, no nose ring,
  no third-eye fire, sharpness, audio present and clear; PASS/FAIL report
  stored on the VideoProject. FAIL returns the workflow to the failed
  stage with reasons.
```

**You should get:** video/voice/music/subtitle agents, FFmpeg composer, validator.

---

## STAGE 13 — Asset Management

```
Generate the upload module:
- StorageService over MinIO (S3 API): buckets projects, assets, finals,
  backups; presigned upload/download URLs.
- Asset CRUD + versioning (AssetVersion), lifecycle rules (temp scene
  files expire in 7 days, finals never expire), checksum (SHA-256) on
  upload, virus-scan hook interface for uploads.
- Backup job: nightly copy of finals bucket + database dump reference to
  the backups bucket; restore instructions in /docs/runbook-backup.md.
- REST: POST /api/assets (multipart), GET /api/assets/{id},
  GET /api/projects/{id}/assets, DELETE (soft) with audit log entry.
```

**You should get:** MinIO storage service, asset APIs, backup job.

---

## STAGE 14 — Publishing Agents

```
Generate in the agent module (publishing package):
- Publishing preconditions (hard rules in code): ValidationAgent PASS,
  CopyrightCheck not HIGH, and an APPROVED Approval row for the project.
  If any is missing the agent refuses and reports why.
- YouTubePublishingAgent: YouTube Data API v3 upload (title, description,
  tags, category, public, selfDeclaredMadeForKids=false, AI-content
  disclosure), custom thumbnail upload, returns the Shorts URL.
  Idempotency key per project — a retry NEVER creates a second video.
- InstagramPublishingAgent: Graph API Reels flow (create container with
  public video URL -> poll status -> publish), caption = title +
  description + hashtags; returns the Reel URL; same idempotency rule.
- Scheduled publishing: publishAt timestamp honoured by a scheduler that
  scans ContentCalendar + approved projects.
- Retry policy: transient errors retry x3 with backoff; auth errors stop
  and raise an Alert (never loop on a bad token).
- Both agents write a PublishingRecord (platform, externalId, URL, cost=0,
  status) and emit publishing.events.
```

**You should get:** YouTube + Instagram agents with idempotency and records.

---

## STAGE 14.5 — Human Approval Workflow *(added in review)*

```
Generate the approval feature across workflow + dashboard modules:
- Approval entity: projectId, requestedBy (system), status
  PENDING/APPROVED/REJECTED, decidedBy, decidedAt, comment, preview links
  (video, thumbnail, title, description, tags).
- When a workflow reaches WAITING_APPROVAL it creates a PENDING Approval
  and notifies via NotificationAgent.
- REST: GET /api/approvals/pending, POST /api/approvals/{id}/approve,
  POST /api/approvals/{id}/reject (comment required on reject; rejection
  returns the workflow to the stage named in the comment flow: SCRIPT,
  VISUALS or VIDEO).
- Full audit trail: every decision is an AuditLog row.
- Timeout rule: approvals older than 48h raise a reminder Alert.
```

**You should get:** approval API, audit trail, workflow integration.

---

## STAGE 15 — Dashboard Backend

```
Generate the dashboard module REST + WebSocket APIs:
- REST: overview stats (videos published, total cost, success rate),
  workflows list/detail, agents list + health, providers + quota + cost,
  approvals queue, calendar, analytics summaries, alerts.
- NotificationAgent (added): sends the owner a message on publish done,
  approval waiting, budget warning, workflow failed — channels: email +
  Telegram/WhatsApp webhook (config-driven), with a Notification row per
  send and retry on failure.
- WebSocket (STOMP): live feeds /topic/workflows, /topic/agents,
  /topic/costs pushing state changes as they happen.
- All endpoints secured with Stage 4 RBAC; pagination + filtering on
  list endpoints; OpenAPI (springdoc) docs generated.
```

**You should get:** dashboard APIs, WebSocket feeds, NotificationAgent.

---

## STAGE 16 — Frontend Setup

```
Generate a Next.js 14 (App Router) + TypeScript project in /frontend:
- Tailwind CSS + ShadCN UI components, light soft theme (pale background,
  white cards, gentle shadows) — no dark heavy styling.
- Zustand for client state, TanStack Query for server state, axios client
  with JWT interceptor + refresh handling.
- Auth: login page, Google OAuth button, protected route layout.
- App shell: sidebar navigation (Overview, Approvals, Workflows, Agents,
  Providers, Calendar, Analytics, Costs, Settings), fully responsive —
  must work well on a phone screen.
- Environment config via NEXT_PUBLIC_API_URL.
```

**You should get:** running Next.js shell with auth and navigation.

---

## STAGE 17 — Dashboard UI

```
Build these pages on the Stage 16 shell, wired to the Stage 15 APIs with
TanStack Query + WebSocket live updates:
1. Executive Dashboard: KPI cards (published count, total views, total
   cost, cost per video), 30-day charts, latest videos table.
2. Approval Queue (added): video player preview, thumbnail, title,
   description, tags; Approve / Reject (with stage + comment) buttons;
   one-tap approve from mobile.
3. Agent Dashboard: agent cards with health, executions, failure rate,
   enable/disable toggle.
4. Workflow Dashboard: pipeline board (columns = states), workflow
   detail timeline with checkpoints and retry buttons.
5. Upload Studio: drag-drop video upload for the manual Flow route,
   project creation form.
6. Provider Dashboard: provider cards, quota bars, cost table, API key
   management (add/rotate/test).
7. Cost Dashboard (added): spend by day/provider/video, budget bar.
8. Analytics Dashboard: per-video views/CTR/retention charts.
9. Calendar: week view of planned and published content.
Every page: loading skeletons, error states, empty states.
```

**You should get:** 9 working dashboard pages.

---

## STAGE 18 — Monitoring

```
Generate observability:
- Micrometer + Prometheus: JVM, HTTP, per-agent, per-provider, Kafka
  consumer lag, workflow state counts, cost counters.
- Grafana dashboards as JSON in /ops/grafana/: platform overview,
  agents, providers & costs, workflows.
- Distributed tracing: Micrometer Tracing -> Tempo/Zipkin; traceId in
  every log line and Kafka envelope.
- Centralised logs: Logback JSON encoder + Loki promtail config in
  docker-compose (profile "observability").
- Alert rules (Prometheus): agent failure rate > 20%, DLQ messages > 0,
  daily cost > 80% of budget, workflow stuck > 30 min.
- AlertManagementAgent: consumes alerts, deduplicates, escalates to
  NotificationAgent, auto-creates Alert rows.
```

**You should get:** metrics, dashboards, tracing, alert rules.

---

## STAGE 18.5 — Testing *(added in review)*

```
Generate the test pack:
- Unit tests for every service/agent not yet covered (target 80% on
  domain + application layers).
- Agent contract tests: every agent runs against a MockProviderAdapter
  returning canned responses; assert output schema + CostRecord written.
- End-to-end test: Testcontainers (Postgres, Kafka, Redis, MinIO) —
  start a workflow with the mock provider, approve it, assert a
  PublishingRecord exists and no duplicate publish on retry.
- API tests with MockMvc + security (401/403 cases).
- Frontend: Vitest for components, one Playwright flow (login ->
  approvals -> approve).
- JaCoCo report wired into CI.
```

**You should get:** full test suite running in CI.

---

## STAGE 19 — Analytics

```
Generate the analytics module + AnalyticsAgent:
- Pulls YouTube Analytics API + Instagram Insights per published video:
  views, watch time, average view duration, CTR, likes, comments,
  shares, subscriber change; stores AnalyticsSnapshot rows (daily).
- Revenue: estimated revenue/RPM where the API provides it.
- Profit view: per-video revenue minus per-video CostRecord total.
- REST + dashboard data endpoints; scheduled daily sync job (02:00).
- Analysis output: best/worst videos, best posting hours, topic
  performance ranking — written to AgentMemory for the Learning Agent.
```

**You should get:** analytics sync, profit-per-video, insight summaries.

---

## STAGE 19.5 — Backup & Disaster Recovery *(added in review)*

```
Generate:
- Scheduled DB backup (pg_dump -> backups bucket, 30-day retention) and
  MinIO bucket replication config.
- RecoveryAgent: on startup, finds workflows stuck in non-terminal
  states, resumes them from checkpoints; on provider outage, switches
  traffic per ProviderManager failover; health watchdog with restart
  hooks for stuck consumers.
- /docs/runbook-recovery.md: restore DB, restore assets, replay DLQ,
  rotate a leaked API key — step by step.
```

**You should get:** backups, RecoveryAgent, recovery runbook.

---

## STAGE 20 — Learning Agent

```
Generate the LearningAgent in the analytics module:
- Inputs: AnalyticsSnapshots, ABTest results, CostRecords, AgentMemory.
- Weekly job: identifies winning patterns (hook style, title pattern,
  thumbnail style, posting hour, topic type) with simple statistics
  (compare top-quartile vs bottom-quartile videos).
- Writes concrete rules back to AgentMemory, e.g. "post Shiva videos
  05:00–07:00", "close-up face thumbnails win", each with evidence counts.
- Script/SEO/Thumbnail agents read these rules via MemoryService.
- REST: GET /api/learning/rules (current learned rules + evidence).
- Guardrail: a rule needs at least 5 videos of evidence; never overwrite
  a human-written channel rule (marked HUMAN in memory).
```

**You should get:** learning loop that measurably improves later videos.

---

## STAGE 21 — Growth Agents *(added in review)*

```
Generate in the agent module (growth package):
- ABTestAgent: for each published video, assigns thumbnail/title variants
  (from ThumbnailGenerationAgent), rotates the live thumbnail on a
  schedule where the platform allows, collects CTR per variant, declares
  a winner at significance threshold, feeds LearningAgent.
- CommunityAgent: fetches comments on published videos (YouTube +
  Instagram), classifies (question, praise, spam, abuse), drafts replies
  in the channel's voice, queues them for one-tap approval in the
  dashboard; auto-hides clear spam only (logged, reversible).
- LocalizationAgent: translates script + subtitles into target languages
  (config list), creates localised metadata per language, stores as
  separate project variants.
- RepurposeAgent: from a finished long video, cuts 3 Shorts (best
  retention segments); from a Short, generates a Community-post text and
  an Instagram carousel script.
Each agent: mocked-provider unit tests + CostRecord accounting.
```

**You should get:** A/B testing, community, localisation, repurposing.

---

## Final checklist — you are done when

- [ ] `mvn clean verify` passes with all tests (incl. Testcontainers E2E)
- [ ] `docker compose up` starts the whole platform
- [ ] A mock-provider workflow goes topic -> approval -> published record
- [ ] Dashboard shows the video in the Approval Queue; approve works from a phone
- [ ] One real Gemini call produces a script and a CostRecord
- [ ] Budget cap pauses a workflow in a test
- [ ] DLQ replay works; a stuck workflow resumes from its checkpoint

**Build order reminder:** Phases, not everything at once —
Phase 1: Stages 1–6 + 10 + 12 + 14 + 14.5 (one provider).
Phase 2: Stages 7, 8, 9, 11, 13, 15, 16, 17 + 2.5 + 18.5.
Phase 3: Stages 18, 19, 19.5, 20, 21.
