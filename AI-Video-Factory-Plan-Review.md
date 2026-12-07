# AI Video Factory Platform — Plan Verification & Additions

**Verdict:** The 20-stage plan is strong and covers the full factory — architecture,
backend, agents, publishing, dashboard, analytics, learning. Verified stage by stage
below. **11 agents and 6 stages are missing** — the most important ones are the
**Approval Gate** (nothing should post without a human OK), the **Copyright Check**
(your channel has had claims), **Cost Control** (paid video APIs burn money fast),
and **CI/CD + Testing** (not in the plan at all).

---

## Stage-by-stage verification

| Stage | Status | Note |
|---|---|---|
| 1 Architecture | ✅ Good | Add: one diagram for the **human approval flow** — who approves what, where the pipeline pauses |
| 2 Backend Foundation | ✅ Good | Add **api-gateway** and **config** modules (Spring Cloud Gateway + central config) |
| 3 Database | ⚠️ Partial | Add entities: **Approval, CostRecord, CopyrightCheck, ContentCalendar, ABTest, AgentMemory, Notification**. Redis for cache/queues state; **pgvector** for agent memory embeddings |
| 4 Security | ✅ Good | Add: API rate limiting, upload file scanning, secrets rotation (Vault), CORS policy |
| 5 Agent Framework | ✅ Good | Add: **agent memory** (short-term context + long-term memory store) — agents are stateless without it |
| 6 Workflow Engine | ✅ Good | Add: **idempotency keys** per step (a retried publish must never double-post), and a **pause-for-approval state** in the state machine |
| 7 Kafka | ✅ Good | Add: one topic per pipeline stage + a **cost-events** topic for spend tracking |
| 8 Provider Layer | ✅ Good | Add: per-provider **quota/rate-limit tracking** and a **cost-per-call table** (feeds the Cost Control agent) |
| 9 Research Agents | ✅ Good | Complete as listed |
| 10 Script Agents | ✅ Good | Add **HookAgent** — first-3-seconds hook writing (decides Shorts retention) |
| 11 Visual Agents | ✅ Good | Add **CharacterConsistencyAgent** — same character face/outfit across scenes (your Bunny/cobra consistency problem) |
| 12 Video Agents | ✅ Good | FFmpeg pipeline must include: loudness normalisation (LUFS), no silent gaps, vertical-native rendering |
| 13 Asset Management | ✅ Good | Add: automatic **backup** of final videos + project files (second storage bucket) |
| 14 Publishing | ⚠️ Partial | Add: **approval gate before publish**, duplicate-post protection, YouTube **AI-generated content disclosure** flag, scheduled-post support |
| 15 Dashboard Backend | ✅ Good | Add: approval-queue API (approve/reject from the dashboard) |
| 16 Frontend Setup | ✅ Good | Add: **mobile-responsive** design (you work from your phone) and light/soft theme |
| 17 Dashboard UI | ⚠️ Partial | Add: **Approval Queue screen** and **Cost/Budget screen** |
| 18 Monitoring | ⚠️ Partial | Add: distributed tracing (Micrometer Tracing + Tempo/Zipkin) and centralised logs (Loki) — Prometheus alone can't trace one video across 30 agents |
| 19 Analytics | ✅ Good | Add: revenue/RPM tracking and per-video cost-vs-return (profit per video) |
| 20 Learning Agent | ✅ Good | Feed it A/B test results (new agent below) |

---

## Missing agents (add these 11)

1. **ApprovalAgent** ⭐ — holds every finished video for human approve/reject before publishing. Your own rule today: nothing posts without QC + your OK.
2. **CopyrightCheckAgent** ⭐ — checks music/audio and reused content BEFORE publish; your channel already has copyright claims (not strikes — this keeps it that way).
3. **CostControlAgent** ⭐ — tracks spend per video and per provider (Veo/Gemini/etc.), daily budget cap, auto-stops the pipeline when the cap is hit.
4. **ContentCalendarAgent** — plans the posting schedule (e.g. your Mon Shiva / Tue Hanuman rotation) and queues topics for the week.
5. **HookAgent** — writes and scores the first-3-seconds hook for Shorts.
6. **CharacterConsistencyAgent** — verifies the same character (face, outfit, colours) in every scene of a video.
7. **LocalizationAgent** — translates scripts/subtitles (Telugu ↔ English ↔ Hindi) and manages dubbing versions.
8. **ABTestAgent** — runs thumbnail/title A/B tests and feeds winners to the Learning Agent.
9. **CommunityAgent** — reads comments, drafts replies, flags spam/abuse for your approval.
10. **NotificationAgent** — sends YOU alerts on your phone (video ready for approval, publish done, budget warning). Different from AlertManagementAgent, which watches system health.
11. **RepurposeAgent** — turns one long video into Shorts, and one Short into other formats/platforms.

**Consistency fix:** `CEOAgent` is in your agent list but no stage defines it.
Define it in Stage 1/5 as the top supervisor that routes work between departments
(research → script → visual → video → publish) — or rename it `SupervisorAgent`.

## Missing stages (add these 6)

- **Stage 2.5 — DevOps & CI/CD:** Docker, Docker Compose (local), GitHub Actions build/test/deploy, dev/prod environments.
- **Stage 5.5 — Agent Memory:** conversation context, long-term memory, pgvector embeddings, memory read/write tools for agents.
- **Stage 14.5 — Human Approval Workflow:** approval queue, approve/reject API, timeout rules, audit trail of who approved what.
- **Stage 18.5 — Testing:** unit tests, agent contract tests (mock providers), end-to-end pipeline test with a sample video, load test on the dashboard APIs.
- **Stage 19.5 — Backup & Disaster Recovery:** DB backups, asset bucket replication, restore drill.
- **Stage 21 — Mobile Companion (optional, later):** simple phone app/web view for approvals and alerts — approve a video with one tap from your phone.

---

## Final complete agent list (42)

**Management:** CEOAgent (Supervisor), WorkflowOrchestratorAgent, ProviderManagerAgent,
CredentialManagementAgent, QueueManagementAgent, PersistenceAgent, AssetManagementAgent,
DashboardAgent, AlertManagementAgent, RecoveryAgent, **CostControlAgent**,
**NotificationAgent**, **ApprovalAgent**

**Research:** TrendAnalysisAgent, TopicSelectionAgent, ResearchAgent, FactCheckAgent,
ComplianceAgent, **ContentCalendarAgent**, **CopyrightCheckAgent**

**Creative:** ScriptGenerationAgent, **HookAgent**, ScenePlanningAgent,
ImageGenerationAgent, VideoGenerationAgent, VoiceGenerationAgent, MusicGenerationAgent,
SubtitleGenerationAgent, ThumbnailGenerationAgent, **CharacterConsistencyAgent**,
**LocalizationAgent**, **RepurposeAgent**

**Publishing:** SEOAgent, MetadataAgent, ValidationAgent, YouTubePublishingAgent,
InstagramPublishingAgent

**Growth:** AnalyticsAgent, LearningAgent, **ABTestAgent**, **CommunityAgent**

---

## Recommended build order (don't build all 20 stages at once)

**Phase 1 — MVP (the pipeline you already run by hand):**
Stages 2, 3, 4 (basic), 5, 6, 10, 12, 14 + Approval workflow + Copyright check.
One provider (Gemini) only. This alone replaces your manual daily work.

**Phase 2 — Factory:**
Stages 7 (Kafka), 8 (multi-provider failover), 9, 11, 13, 15, 16, 17 + CI/CD + Testing.

**Phase 3 — Growth brain:**
Stages 18, 19, 20 + A/B testing, Community, Localization, Cost analytics.

*Note: the starter project already built (`video-agent`, Spring AI + Gemini,
6 agents) is the seed of Phase 1 — this platform grows from it, it does not replace it.*
