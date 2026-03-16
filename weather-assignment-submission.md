# Weather Assignment — Submission Notes

## What Was Built

The assignment asked for a Go implementation of a weather bot that integrates with Zulip.

To validate the full end-to-end behavior before implementing in Go, a reference implementation was built first in Java. Both implementations share the same architecture, environment, and Zulip setup on the server.

The bot supports two operating modes:

- **Scheduled publishing**: periodically fetches a weather forecast from OpenWeatherMap and posts it to a configured Zulip stream and topic
- **Interactive mode**: listens for messages in a Zulip stream; when a user posts a city name, the bot replies in the same topic with the forecast for that location

---

## Architecture

```
OpenWeatherMap API
       │
       ▼
  ForecastProvider          ← fetches and formats the forecast
       │
       ▼
  WeatherPublisher          ← orchestrates fetch + send
       │
       ▼
  ZulipClient               ← sends messages, manages event queue
       │
       ▼
    Zulip stream
```

**Scheduled mode** runs a loop in the main thread: fetch → post → sleep → repeat.

**Interactive mode** runs on a separate thread. It registers a Zulip event queue and long-polls for new messages. When a message arrives in the configured stream, the bot strips HTML from the content, treats it as a city name, fetches the forecast, and replies in the same topic. The bot ignores its own messages to avoid reply loops.

---

## Live Environment

- **Server**: `192.0.2.10`
- **User**: `deploy`
- **Base folder**: `~/weather-deployment-example`

Directory layout:

```
~/weather-deployment-example/
├── zulip/                  ← Zulip Docker Compose setup
└── weather-app-java/       ← Java reference implementation
```

Infrastructure status:

- Docker is installed on the server
- Zulip is running via the official `zulip/docker-zulip` Docker Compose setup
- The Zulip organization was created successfully
- The `weather` stream exists
- The Java bot is running in Docker and posting to Zulip successfully

---

## Zulip Setup

Zulip runs from `~/weather-deployment-example/zulip`.

```bash
cd ~/weather-deployment-example/zulip
docker compose up -d
docker compose ps
docker compose logs -f zulip
```

---

## Java Reference App

### Location

```
~/weather-deployment-example/weather-app-java
```

### Configuration

The app is configured via `~/weather-deployment-example/weather-app-java/.env`:

```text
OPENWEATHER_API_KEY=replace-with-openweather-api-key
WEATHER_LOCATION=Montreal
PUBLISH_INTERVAL_SECONDS=300
ENABLE_SCHEDULED_PUBLISHING=true
ENABLE_INTERACTIVE_MODE=true
ZULIP_URL=https://zulip
ZULIP_ALLOW_INSECURE_TLS=true
ZULIP_HOST_HEADER=192.0.2.10
ZULIP_BOT_EMAIL=weather-bot@example.com
ZULIP_BOT_API_KEY=replace-with-zulip-bot-api-key
ZULIP_STREAM=weather
ZULIP_TOPIC=forecast
JAVA_TOOL_OPTIONS=-Dsun.net.http.allowRestrictedHeaders=true
```

Key variables:

| Variable | Purpose |
|----------|---------|
| `WEATHER_LOCATION` | Default city for scheduled publishing |
| `PUBLISH_INTERVAL_SECONDS` | How often the scheduled forecast posts (seconds) |
| `ENABLE_SCHEDULED_PUBLISHING` | Enables/disables the periodic forecast post |
| `ENABLE_INTERACTIVE_MODE` | Enables/disables message-driven weather replies |
| `ZULIP_STREAM` | Zulip stream the bot reads from and posts to |
| `ZULIP_TOPIC` | Default topic used by scheduled publishing |
| `ZULIP_ALLOW_INSECURE_TLS` | Required because Zulip uses a self-signed cert in this setup |
| `ZULIP_HOST_HEADER` | Overrides the HTTP Host header (needed for Docker-internal routing) |

### Build and Run

```bash
cd ~/weather-deployment-example/weather-app-java
docker compose up -d --build
```

Check logs:

```bash
docker compose logs -f weather-bot-java
```

Expected output when working:

```
INFO: Published weather update successfully
```

If `.env` changes, restart with:

```bash
docker compose down
docker compose up -d --build
```

---

## How to Verify the Bot Is Working

### 1. Check scheduled publishing

Wait up to 5 minutes (configured interval) and query the last 10 messages in the `weather` stream:

```bash
curl -k -u "weather-bot@example.com:replace-with-zulip-bot-api-key" \
  -H "Host: 192.0.2.10" \
  "https://localhost/api/v1/messages?anchor=newest&num_before=10&num_after=0&narrow=%5B%7B%22operator%22%3A%22stream%22%2C%22operand%22%3A%22weather%22%7D%2C%7B%22operator%22%3A%22topic%22%2C%22operand%22%3A%22forecast%22%7D%5D"
```

### 2. Trigger interactive mode

Post a city name as a second user to the `weather` stream:

```bash
curl -k -u "tester@example.com:replace-with-test-user-api-key" \
  -H "Host: 192.0.2.10" \
  -X POST "https://localhost/api/v1/messages" \
  --data-urlencode "type=stream" \
  --data-urlencode "to=weather" \
  --data-urlencode "topic=forecast" \
  --data-urlencode "content=Toronto"
```

The bot will reply in the same topic with the forecast for Toronto. Run the query from step 1 again to confirm the reply appeared.

### Expected messages in the stream

After both steps you should see:

- A scheduled forecast for Montreal posted by the bot
- A forecast for Toronto posted by the bot in response to the interactive request

---

## Notes

- The assignment deliverable is the **Go implementation**. The Java app was built first as a reference to validate the behavior, the Zulip setup, and the OpenWeatherMap integration end-to-end before porting to Go.
- Both the Java reference app and the Go implementation follow the same architecture and use the same `.env` configuration format.
- The Zulip instance uses a self-signed TLS certificate, which is why `ZULIP_ALLOW_INSECURE_TLS=true` and the `-k` flag are used in curl commands.
