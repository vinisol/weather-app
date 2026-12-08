# Go Implementation — Status

## Overview

This document tracks the progress of the Go port of the weather bot. The Java version is fully working on the server and serves as the reference implementation. The Go version follows the same architecture and configuration format.

**Reference implementation:** Java (complete and deployable with Docker)
**Target implementation:** Go (in progress)

---

## Tasks

### Task 1 — Project scaffold, config, and application entry point
**Goal:** the complete app skeleton compiles and runs end-to-end, exits cleanly with a useful error on bad config, and handles OS shutdown signals correctly from the start.

**Deliverables:**
- `go.mod` — module initialization, no external dependencies
- `config.go` — `Config` struct and `LoadConfig()` reading all environment variables
- `main.go` — full entry point: config loading, both-modes-disabled guard, OS signal handling, goroutine slot for interactive mode, scheduled loop slot
- `config_test.go` — all defaults, all overrides, each missing required variable, invalid interval value

**Status:** `[ ] Not started`

---

### Task 2 — OpenWeather client
**Goal:** given a city name and API key, return a correctly formatted forecast string with no network calls made from tests.

**Deliverables:**
- `openweather.go` — `ForecastProvider` interface, `OpenWeatherClient` implementation, JSON response structs, HTTP call and formatting logic
- `openweather_test.go` — three test cases using hardcoded JSON: normal response, empty list, mixed valid/invalid entries

**Status:** `[ ] Not started`

---

### Task 3 — Zulip message sending and scheduled publishing
**Goal:** the app posts a formatted forecast to a Zulip stream on a configurable interval — a fully working scheduled weather bot.

**Deliverables:**
- `zulip.go` — `MessageSender` interface, `ZulipClient` with Basic auth, form-encoded body, custom Host header, insecure TLS support
- `publisher.go` — `Publisher` struct, `PublishOnce`, `RunScheduled` with ticker and context cancellation
- `publisher_test.go` — recording fakes for both interfaces
- Wired into `main.go` so scheduled mode is fully functional end-to-end

**Status:** `[ ] Not started`

---

### Task 4 — Zulip event queue — data types and API methods
**Goal:** the client can register a Zulip message event queue, long-poll for events, and fetch the bot's own email.

**Deliverables:**
- Data structs added to `zulip.go`: `EventQueueRegistration`, `MessageEvent`, `ZulipMessage` with JSON tags for snake_case fields
- `RegisterMessageQueue()` — POST `/api/v1/register`
- `GetEvents()` — GET `/api/v1/events` with per-request timeout
- `FetchOwnEmail()` — GET `/api/v1/users/me`
- `InteractiveClient` interface composing `MessageSender` with the three new methods

**Status:** `[ ] Not started`

---

### Task 5 — Interactive responder — message handling and filtering
**Goal:** given a Zulip message, the bot correctly decides whether to respond, what location to use, and what to do on forecast failure — fully covered by tests before the event loop exists.

**Deliverables:**
- `responder.go` — `Responder` struct, `handleMessage` with HTML stripping, topic resolution, forecast call, and failure reply
- Filtering logic: stream type, correct stream, own-message (by fetched email and by config email), blank content after HTML stripping
- `responder_test.go` — all cases covered: valid city, own message ignored, wrong stream ignored, direct message ignored, blank content ignored, forecast error sends failure reply

**Status:** `[ ] Not started`

---

### Task 6 — Interactive responder — event loop and full wiring
**Goal:** the bot runs interactively end-to-end — registers the queue, polls for messages, retries cleanly on failure, and shuts down gracefully.

**Deliverables:**
- `Run(ctx)` added to `responder.go` — fetches own email once at startup, registers the queue, loops calling `GetEvents`, retries with 5-second sleep on error, stops on context cancellation
- Wired into `main.go` — launched as a goroutine when `ENABLE_INTERACTIVE_MODE=true`
- Test coverage for the retry behaviour

**Status:** `[ ] Not started`

---

### Task 7 — Docker, deployment, and end-to-end verification
**Goal:** the app runs in Docker on the server, connects to the live Zulip instance, and the full flow is verified for both modes.

**Deliverables:**
- `Dockerfile` — two-stage build: `golang:1.22-alpine` builder with dependency cache layer, `scratch` final image containing only the binary (~10 MB)
- `docker-compose.yml` — `env_file`, external Zulip network, `restart: unless-stopped`
- `.env.example` — all variables with placeholder values
- Deployed to a configured environment, scheduled posts verified in the `weather` stream, interactive reply verified via curl

**Status:** `[ ] Not started`

---

## Progress

| Task | Description | Status |
|------|-------------|--------|
| 1 | Scaffold, config, entry point | `[ ] Not started` |
| 2 | OpenWeather client | `[ ] Not started` |
| 3 | Zulip send + scheduled publishing | `[ ] Not started` |
| 4 | Zulip event queue | `[ ] Not started` |
| 5 | Responder — message handling | `[ ] Not started` |
| 6 | Responder — event loop + wiring | `[ ] Not started` |
| 7 | Docker + deployment | `[ ] Not started` |

---

## Notes

- Each task ends with a working, testable state before the next one begins
- Tasks 3 and 6 are the two milestones where the full app can be run end-to-end: Task 3 produces a working scheduled bot, Task 6 adds interactive mode
- The Go implementation uses only the standard library — no external dependencies
- The final Docker image is significantly smaller than the Java reference (~10 MB vs ~200 MB)
