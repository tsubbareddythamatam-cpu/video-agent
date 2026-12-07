# AI Video Factory — Frontend

A light, soft, phone-friendly dashboard for the Spring Boot + Spring AI
backend in the parent project.

## Run it

Requirements: Node.js 20+ (Next.js 14 also supports current Node LTS releases).

```bash
cd frontend
cp .env.example .env.local       # optional; edit the API URL if needed
npm install
npm run dev
```

Open http://localhost:3000.

The frontend calls the backend at:

1. the API URL saved on the **Settings** page (stored in this browser), or
2. `NEXT_PUBLIC_API_URL` from `.env.local`, or
3. `http://localhost:8080` when neither is set.

Start the backend separately from the parent project:

```bash
mvn spring-boot:run
```

Useful scripts:

```bash
npm run dev        # development server
npm run build      # production build
npm run start      # run the production build
npm run typecheck  # TypeScript check
```

## Pages

| Page | Purpose |
|---|---|
| `/` | Executive overview: job status totals, today's cost, Flow credits, recent jobs |
| `/approvals` | Human approval queue with approve/reject actions |
| `/workflows` | Start jobs, open a job by ID, inspect status/script/prompt/metadata/links |
| `/agents` | Agent cards and health values |
| `/providers` | Provider information (when returned by overview) and cost summaries |
| `/analytics` | Published-video table with editable views/likes/comments |
| `/learning` | Learned and human channel rules as cards |
| `/settings` | Browser-local API URL and budget display settings |

Every data page has loading skeletons plus explicit error and empty states.
The sidebar collapses behind a menu button on phone-sized screens.

## API contract used

The axios client adds the configured base URL to these paths:

```text
GET  /api/dashboard/overview
GET  /api/dashboard/approvals
GET  /api/dashboard/agents

POST /api/pipeline/run                 { "topic": "..." } -> { "jobId": "..." }
GET  /api/pipeline/{jobId}
POST /api/pipeline/{jobId}/resume
POST /api/pipeline/{jobId}/approve
POST /api/pipeline/{jobId}/reject      { "reason": "...", "stage": "SCRIPT" }
POST /api/pipeline/{jobId}/post

GET  /api/analytics/videos
PUT  /api/analytics/videos/{id}/stats  { "views": 0, "likes": 0, "comments": 0 }

GET  /api/learning/rules
```

Reject stages accepted by the UI are `SCRIPT`, `PROMPT`, `VIDEO`, and
`METADATA`.

### Response flexibility

The UI accepts either a direct JSON array or a wrapper object for list
endpoints. Recognised list keys include `jobs`, `recentJobs`, `approvals`,
`agents`, `providers`, `videos`, `rules`, `items`, and `data`.

A job is expected to use `jobId` (the backend's current field) or `id`, and
may provide:

```text
topic, status, script, videoPrompt (or prompt), videoFile, thumbnailFile,
qcReport / qcVerdict, copyrightRisk, copyrightReport, title, description,
tags (comma-separated string or array), youtubeUrl, instagramUrl,
estimatedCostInr, flowCreditsUsed, error
```

The overview may provide status counts as `jobsByStatus`, `statusCounts`, or
`counts`; today's cost as `todayCostInr`, `todaysCostInr`, `todayCost`,
`costTodayInr`, or `dailyCostInr`; and Flow credits as
`flowCreditsUsedToday`, `todayFlowCredits`, `flowCreditsUsed`, or
`flowCredits`.

## Configuration notes

- `NEXT_PUBLIC_API_URL` is read at build/start time by Next.js. Changing it
  requires restarting the frontend.
- The Settings page can override the API URL in one browser without a
  rebuild. Its value is stored through Zustand persistence in localStorage.
- The Settings budget is **display-only**. The backend budget guard is
  controlled by `VIDEO_AGENT_DAILY_BUDGET_INR` / `video-agent.daily-budget-inr`.
- If the frontend and backend are opened from different origins, the backend
  must allow CORS for the frontend origin.
