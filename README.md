# Video Agent Pipeline — Spring AI (Java) · AI Video Factory

An agent pipeline that does what we do by hand today for **Aaradhya Telugu Channel**:

```
topic ─► ScriptAgent ─► PromptAgent ─► VideoAgent ─► QcAgent ─► CopyrightCheckAgent ─► MetadataAgent
         (Telugu        (890–900 char   (Flow free    (frames +   (LOW/MEDIUM/HIGH;     (title, desc,
          script)        Veo prompt)     or Veo API)   vision AI)  HIGH blocks)          10 tags, thumb)
                                                                                            │
        PostingAgent ◄── APPROVED ◄── ApprovalAgent (human gate: WAITING_APPROVAL) ◄───────┘
        (YouTube + Instagram)          + ABTestAgent variants generated at the metadata stage
                                       CostControlAgent records every run (Rs + Flow credits)
```

**Nothing is posted without QC PASS + copyright check + your approval.**
After metadata, the job parks at `WAITING_APPROVAL`. You review it, approve
(or reject it back to a stage), and only then can it be posted.

**Phase status: Phase 1 ✅ · Phase 2 ✅ · Phase 3 ✅** (details below).

## The agents (grouped by department)

**Pipeline (the line itself)**
| Agent | Job |
|---|---|
| ScriptAgent | topic (+ optional research brief) → timed Telugu script |
| PromptAgent | script → 890–900 char video-generation prompt |
| VideoAgent | prompt → clip (Google Flow manual mode; Veo API hook) |
| QcAgent | 3 frames + vision AI vs channel rules (no nose ring, no third-eye fire, sharp) |
| CopyrightCheckAgent | script + planned audio → LOW / MEDIUM / HIGH risk; HIGH blocks |
| MetadataAgent | title, description, exactly 10 tags, thumbnail frame |
| ApprovalAgent | parks the job at WAITING_APPROVAL with a review summary |
| PostingAgent | YouTube upload (Data API v3) + Instagram Reels (Graph API) |

**Management**
| Agent | Job |
|---|---|
| CostControlAgent | per-run cost log (`work/cost-log.csv`) + daily budget guard (0 = free-only) |
| ApprovalAgent | the human gate (above) |
| NotificationAgent | WAITING_APPROVAL / POSTED alerts → `work/notifications.log` + optional webhook |
| AssetService | versioned local asset store with SHA-256 (`work/assets/` + index) |
| AgentRegistry | lists every agent in the factory + health (dashboard) |

**Research** (chain: Trend → Topic → Research → FactCheck → Compliance)
| Agent | Job |
|---|---|
| TrendAnalysisAgent | 10 candidate topics for a niche |
| TopicSelectionAgent | picks the one strongest topic |
| ResearchAgent | story / key facts / names / emotional core brief |
| FactCheckAgent | corrects or deletes unsupported claims, marks [UNVERIFIED] |
| ComplianceAgent | PASS/FAIL vs YouTube + Instagram policy |
| CopyrightCheckAgent | reused-audio risk (above) |

**Creative / growth**
| Agent | Job |
|---|---|
| ABTestAgent | 3 title variants + 3 thumbnail-text variants per job; winner recorded via API |
| LocalizationAgent | Hindi + English variants of title / description / tags |
| RepurposeAgent | community-post text + 3 hooks from a finished script (`work/repurpose/`) |
| CommunityAgent | draft replies to viewer comments (draft only — never posts) |

**Growth brain**
| Agent | Job |
|---|---|
| AnalyticsAgent | published-video store (`work/analytics.json`): url, platform, title, views/likes/comments |
| LearningAgent | cost log + job checkpoints + analytics → learned rules (`work/learned-rules.md`); HUMAN channel rules are never overwritten |

**Platform (not agents, but part of the factory)**
- **Free-only provider layer** — failover chain Gemini free tier → local Ollama
  → free-key OpenAI/Claude/DeepSeek → free media providers. The paid-key
  environment variables are not used; configure only `*_FREE_*` credentials.
- **Free media providers** — Muse-compatible endpoint, Hugging Face free
  inference, Pollinations, and local ComfyUI. Configured providers are tried
  in that order while quota is available. Generated images are composed
  into a vertical MP4 locally with FFmpeg.
- **Quota policy** — edit `work/free-quota.properties` to change quota limits
  without source-code changes. Estimated usage is persisted in
  `work/free-quota-usage.properties` and resets 24 hours after first use per
  provider. Jobs pause at their last stage, notify through the configured
  notification log/webhook, and automatically retry after the next reset.
  Provider limits are local estimates, not verified account balances; free
  tiers and reset rules vary by provider. Set only credentials that cannot
  incur charges on your account.
  A request is served whole by one provider; failover tries the next provider
  for the whole request. Provider balances cannot be combined or split.
- **Kafka events (optional)** — lifecycle + cost events to `video-factory.jobs`
  / `video-factory.costs` with an idempotent sample consumer + DLQ. Off by default.
- **Checkpoints** — every job is written to `work/jobs/<jobId>.json` after each
  stage and reloaded on startup. A restart never loses a job.

## What you need

| Thing | Where to get it | Cost |
|---|---|---|
| JDK 21 + Maven | your dev machine | free |
| Gemini free-tier API key | https://aistudio.google.com/apikey | free quota; account billing must be disabled to prevent charges |
| ffmpeg | https://ffmpeg.org (must be on PATH) | free |
| YouTube Data API v3 + OAuth client_secrets.json | Google Cloud Console | free |
| Instagram Graph API token | Meta for Developers app for @Subbu_t_naany | free |
| (optional) explicitly free-tier OpenAI / Anthropic / DeepSeek credentials, Ollama | provider sites / local install | varies; confirm billing is disabled |
| (optional) Kafka broker | docker-compose (Stage 2.5 of the plan) | free |

## Setup

```bash
# 1. Gemini key from an account configured for free-tier-only use
export GEMINI_FREE_API_KEY=<redacted>

# 2. YouTube OAuth (step 4 below) — put the downloaded file here:
#    video-agent/client_secrets.json

# 3. Instagram (posting step only)
export INSTAGRAM_ACCESS_TOKEN=<redacted>
export INSTAGRAM_USER_ID=...

# 4. Run
mvn spring-boot:run
```

### Optional config (all in `application.yml`, env-var driven)

| Env var | Default | What it does |
|---|---|---|
| `VIDEO_AGENT_DAILY_BUDGET_INR` | `0` | 0 = free-only mode; >0 = daily spend cap in Rs |
| `VIDEO_AGENT_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://127.0.0.1:3000` | Comma-separated web app origins allowed to call the API |
| `GEMINI_FREE_API_KEY` | unset | activates Gemini only with a free-tier-only account/key |
| `OPENAI_FREE_API_KEY` / `OPENAI_MODEL` | unset / `gpt-4o-mini` | activates OpenAI when the credential is confirmed free |
| `ANTHROPIC_FREE_API_KEY` / `CLAUDE_MODEL` | unset / `claude-sonnet-4-5` | activates Claude when the credential is confirmed free |
| `DEEPSEEK_FREE_API_KEY` / `DEEPSEEK_BASE_URL` / `DEEPSEEK_MODEL` | unset | activates DeepSeek when the credential is confirmed free |
| `OLLAMA_BASE_URL` / `OLLAMA_MODEL` | unset / `llama3.1` | activates local Ollama (e.g. `http://localhost:11434`) |
| `VIDEO_AGENT_PROVIDER_ORDER` | `gemini,ollama,openai,claude,deepseek` | failover order |
| `FREE_QUOTA_RESUME_CHECK_MS` | `60000` | how often the backend checks for quota-paused jobs to resume |
| `VIDEO_AGENT_KAFKA_ENABLED` | `false` | true = publish lifecycle/cost events to Kafka |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | broker address when Kafka is on |
| `VIDEO_AGENT_NOTIFY_WEBHOOK_URL` | unset | POST notifications as JSON here too (Telegram/WhatsApp bridge, ntfy…) |
| `YOUTUBE_CLIENT_SECRETS` | `./client_secrets.json` | YouTube OAuth client file path |
| `VIDEO_AGENT_WORKDIR` | `./work` | where prompts, clips, logs, checkpoints and stores live |

### Step 4 in detail — YouTube upload setup

1. Go to https://console.cloud.google.com → create (or pick) a project.
2. **APIs & Services → Library** → enable **YouTube Data API v3**.
3. **APIs & Services → Credentials → Create Credentials → OAuth client ID**,
   application type **Desktop app**. (If asked, configure the consent screen
   first: External, app name anything, add your channel Google account as a
   test user.)
4. Download the JSON and save it as `client_secrets.json` in the project
   root (or set the env var `YOUTUBE_CLIENT_SECRETS` to its path).
5. The first time a job is posted, a browser opens for a one-time channel
   sign-in (local receiver on port 8888). The token is cached in
   `work/tokens/` — later posts need no sign-in. If `client_secrets.json`
   is missing, posting fails with a message telling you exactly this.

## Use it

### Mobile app

The Expo Android/iOS app lives in [`mobile/`](mobile/README.md). Run `npm install` and
`npm start` there, then configure the backend address in the app's Settings for
your device or emulator.

### Research first (optional, recommended)

```bash
# Run the research chain for a niche -> trends, chosen topic, fact-checked
# brief, compliance verdict:
curl -X POST localhost:8080/api/pipeline/research -H "Content-Type: application/json" \
     -d '{"niche":"Shiva stories for Karthika Masam"}'

# Then start the job WITH the returned brief so ScriptAgent stays factual:
curl -X POST localhost:8080/api/pipeline/run -H "Content-Type: application/json" \
     -d '{"topic":"<selectedTopic from research>","brief":"<brief from research>"}'
```

### The pipeline

```bash
# Start a run (optional "audio" overrides the planned-audio note used by
# the copyright check; default is AI-generated music, no film songs)
curl -X POST localhost:8080/api/pipeline/run -H "Content-Type: application/json" \
     -d '{"topic":"Shiva opens his eyes"}'
# -> {"jobId":"..."}

# Check progress (script, prompt, QC, copyright risk, metadata, A/B variants, cost)
curl localhost:8080/api/pipeline/<jobId>

# Manual Flow mode: the run pauses at the VIDEO stage and saves the prompt to
# work/prompts/. Paste it into Google Flow, download the clip to
# work/inbox/<same-name>.mp4, then:
curl -X POST localhost:8080/api/pipeline/<jobId>/resume

# The job now waits at WAITING_APPROVAL (you also get a notification in
# work/notifications.log). Review it with the GET above, then:
# Approve:
curl -X POST localhost:8080/api/pipeline/<jobId>/approve
# …or reject it back to a stage (SCRIPT, PROMPT, VIDEO or METADATA) —
# the pipeline re-runs from that stage and parks at the gate again:
curl -X POST localhost:8080/api/pipeline/<jobId>/reject -H "Content-Type: application/json" \
     -d '{"reason":"dialogue line is weak","stage":"SCRIPT"}'

# Post an APPROVED job to YouTube + Instagram:
curl -X POST localhost:8080/api/pipeline/<jobId>/post
```

### A/B, localization, repurpose (per job)

```bash
# A/B variants are generated automatically at the metadata stage
# (titleVariants + thumbnailTextVariants on the job). Record the winner:
curl -X POST localhost:8080/api/pipeline/<jobId>/ab-winner -H "Content-Type: application/json" \
     -d '{"variant":"<the winning title or thumbnail text>"}'

# Hindi + English metadata variants (stored on the job):
curl -X POST localhost:8080/api/pipeline/<jobId>/localize

# Community-post + 3 hooks pack (also saved to work/repurpose/<jobId>.md):
curl -X POST localhost:8080/api/pipeline/<jobId>/repurpose
```

### Dashboard, assets, analytics, learning, community

```bash
curl localhost:8080/api/dashboard/overview    # jobs by status, today's cost/credits, budget, provider usage
curl localhost:8080/api/dashboard/agents      # every agent + health
curl localhost:8080/api/dashboard/approvals   # the approval queue (WAITING_APPROVAL jobs)

curl -F file=@clip.mp4 localhost:8080/api/assets        # save (versioned, SHA-256 recorded)
curl localhost:8080/api/assets                          # index
curl localhost:8080/api/assets/clip-v2.mp4              # download by stored name

curl -X POST localhost:8080/api/analytics/videos -H "Content-Type: application/json" \
     -d '{"url":"https://youtube.com/shorts/...","platform":"youtube","title":"...","jobId":"<jobId>"}'
curl localhost:8080/api/analytics/videos
curl -X PUT localhost:8080/api/analytics/videos/<id>/stats -H "Content-Type: application/json" \
     -d '{"views":1200,"likes":300,"comments":25}'

curl localhost:8080/api/learning/rules        # HUMAN rules + learned rules + metrics (also writes work/learned-rules.md)

curl -X POST localhost:8080/api/community/draft-reply -H "Content-Type: application/json" \
     -d '{"comment":"Super video anna!"}'     # -> {"reply":"..."} draft only, nothing is posted
```

## Copyright check

After QC passes, `CopyrightCheckAgent` reads the script + planned audio and
rates the risk **LOW / MEDIUM / HIGH**:

- **HIGH** (film/movie song, reused commercial audio or footage) → the job
  stops at `COPYRIGHT_BLOCKED`. It never reaches metadata or approval.
- **MEDIUM / LOW** → the job continues; the risk and reasons are stored on
  the job (`copyrightRisk`, `copyrightReport`) so you see them at approval.

Pass a different planned audio when starting a run if needed:
`-d '{"topic":"...","audio":"temple veena recording by me"}'`.

## Cost control & budget

`CostControlAgent` records **every** agent run — in memory and appended to
`work/cost-log.csv` (today's total is re-read from the file on restart, so
the daily cap survives restarts). Gemini free-tier calls cost Rs 0; a Flow
clip costs **10 Flow credits** (tracked separately, not rupees). Provider
usage (which provider served each chat call) goes to
`work/provider-usage.csv`. Job totals are on the job itself:
`estimatedCostInr`, `flowCreditsUsed`.

Budget (`video-agent.daily-budget-inr`, env var `VIDEO_AGENT_DAILY_BUDGET_INR`):

- **0 (default) = free-only mode.** Any step that would cost money stops
  the pipeline with a clear error.
- **> 0** = the pipeline stops as soon as today's total passes the budget.

## Kafka events (optional)

Set `VIDEO_AGENT_KAFKA_ENABLED=true` (and `KAFKA_BOOTSTRAP_SERVERS` if not
`localhost:9092`) and lifecycle events (`JOB_CREATED`, `STAGE_COMPLETED`,
`WAITING_APPROVAL`, `APPROVED`, `REJECTED`, `POSTED`) are published to
`video-factory.jobs`, cost events to `video-factory.costs`, as a JSON
envelope `{eventId, type, jobId, timestamp, payload}`. `JobsEventConsumer`
shows the idempotent-consumer pattern (duplicate eventIds are skipped);
failed records are retried twice and dead-lettered to `<topic>.DLT`.
With Kafka off (default) the same events are simply logged.

## Honest limits (same as our manual workflow)

- **Video generation is the only non-automatic step by default.** Google Flow's free
  tier (50 credits/day) needs your Google sign-in + phone "Yes" tap. The pipeline
  therefore *pauses* at the video stage instead of pretending. A Veo API mode
  (paid per clip) can be added to `VideoAgent` later — in free-only mode the
  budget guard would stop it until you set a daily budget.
- **Instagram** Reels API needs the video at a **public URL** — host the mp4
  (e.g. your own server / S3 / Drive direct link) before the publish step.
- **Analytics stats are hand-entered** (PUT stats) until YouTube/Instagram
  analytics APIs are wired into AnalyticsAgent.
- **CommunityAgent drafts only.** It never posts a reply anywhere.

## Project layout

```
src/main/java/com/subba/videoagent/
├── VideoAgentApplication.java
├── model/
│   ├── VideoJob.java            shared state between agents (+ checkpoints)
│   ├── VideoAnalytics.java      one published video in the analytics store
│   └── AssetInfo.java           one stored asset (name, SHA-256, version)
├── agent/                       every class implements the Agent interface
│   ├── Agent.java               the common agent contract (name/run/health)
│   ├── ScriptAgent.java         topic -> Telugu script (via provider chain)
│   ├── PromptAgent.java         script -> 890–900 char prompt
│   ├── VideoAgent.java          prompt -> clip (Flow manual / Veo API hook)
│   ├── QcAgent.java             frames + vision check (channel rules)
│   ├── CopyrightCheckAgent.java script + audio -> LOW/MEDIUM/HIGH risk
│   ├── MetadataAgent.java       title, description, 10 tags, thumbnail
│   ├── ABTestAgent.java         title + thumbnail-text variants, winner support
│   ├── ApprovalAgent.java       parks the job at WAITING_APPROVAL
│   ├── CostControlAgent.java    per-run cost log, budget guard, provider usage
│   ├── NotificationAgent.java   notifications.log + optional webhook
│   ├── PostingAgent.java        YouTube upload + Instagram Reels
│   ├── TrendAnalysisAgent.java  research chain 1/5
│   ├── TopicSelectionAgent.java research chain 2/5
│   ├── ResearchAgent.java       research chain 3/5
│   ├── FactCheckAgent.java      research chain 4/5
│   ├── ComplianceAgent.java     research chain 5/5
│   ├── LocalizationAgent.java   Hindi + English metadata variants
│   ├── RepurposeAgent.java      community post + hooks pack
│   ├── CommunityAgent.java      comment reply drafts (never posts)
│   ├── AnalyticsAgent.java      published-video store (work/analytics.json)
│   └── LearningAgent.java       learned rules from the factory's own records
├── provider/
│   ├── ProviderAdapter.java          one chat provider (config-gated)
│   ├── ChatClientProviderAdapter.java Spring AI ChatClient-backed adapter
│   ├── ProviderConfig.java           builds gemini/openai/claude/deepseek/ollama
│   └── ProviderManagerService.java   ordered failover chain + usage recording
├── event/
│   ├── PipelineEvent.java            event envelope + topic names
│   ├── EventPublisher.java           facade used by PipelineService
│   ├── LoggingEventPublisher.java    default (Kafka off)
│   ├── KafkaEventPublisher.java      Kafka on
│   ├── KafkaConfig.java              producer/consumer factories + DLQ
│   └── JobsEventConsumer.java        idempotent sample consumer
├── service/
│   ├── PipelineService.java     orchestrator + checkpoints (stops at first failure)
│   ├── ResearchService.java     runs the 5-agent research chain
│   ├── AssetService.java        versioned asset store (work/assets)
│   └── AgentRegistry.java       every agent + health, for the dashboard
└── controller/
    ├── PipelineController.java  run / research / approve / reject / post / ab-winner / localize / repurpose
    ├── DashboardController.java overview / agents / approvals
    ├── AssetController.java     upload / list / download
    ├── AnalyticsController.java record / list / update stats
    ├── LearningController.java  GET /api/learning/rules
    └── CommunityController.java POST /api/community/draft-reply
```

## Phase status

- **Phase 1 ✅** — the pipeline itself: script → prompt → video → QC →
  copyright → metadata → human approval gate → YouTube + Instagram posting,
  with cost control and the free-only budget guard.
- **Phase 2 ✅** — agent framework (common `Agent` interface + registry),
  provider failover layer, Kafka events with DLQ (opt-in), the 5-agent
  research chain, the asset store, dashboard backend APIs, job checkpoints
  with restart reload.
- **Phase 3 ✅** — analytics store + stats API, learning rules from the
  factory's own records (HUMAN rules protected), A/B title/thumbnail
  variants + winner recording, notifications (log + webhook), Hindi/English
  localization, repurposing packs, community reply drafts.

## Ideas to extend later

- `@Scheduled` daily run (one Short/day, like the old 4:30 AM routine)
- A dashboard UI (the Phase 2 plan's Next.js frontend) over the dashboard APIs
- YouTube/Instagram analytics APIs feeding AnalyticsAgent automatically
- MusicAgent (Suno / generated bgm) between Video and QC
- Persist jobs in PostgreSQL instead of JSON checkpoints
