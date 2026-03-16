# weather-app-java

A weather bot that integrates with [OpenWeatherMap](https://openweathermap.org/) and [Zulip](https://zulip.com/). Runs inside Docker.

## What it does

The bot supports two independent modes that can run together or separately:

**Scheduled publishing** — fetches a weather forecast for a configured city and posts it to a Zulip stream on a fixed interval.

**Interactive mode** — listens for messages in a Zulip stream. When a user posts a city name, the bot replies in the same topic with the forecast for that city.

---

## Requirements

- Docker and Docker Compose
- Zulip already running with a `zulip_default` Docker network available
- An OpenWeatherMap API key
- A Zulip bot email and API key

---

## Configuration

The app is configured entirely via environment variables. Copy `.env.example` to `.env` and fill in the values:

```bash
cp .env.example .env
```

| Variable | Required | Description |
|----------|----------|-------------|
| `OPENWEATHER_API_KEY` | Yes | OpenWeatherMap API key |
| `WEATHER_LOCATION` | Yes | Default city for scheduled publishing (e.g. `Montreal`) |
| `PUBLISH_INTERVAL_SECONDS` | Yes | How often the scheduled forecast posts (e.g. `300` for 5 minutes) |
| `ENABLE_SCHEDULED_PUBLISHING` | Yes | `true` to enable periodic forecast posts |
| `ENABLE_INTERACTIVE_MODE` | Yes | `true` to enable message-driven weather replies |
| `ZULIP_URL` | Yes | Base URL the container uses to reach Zulip (e.g. `https://zulip`) |
| `ZULIP_ALLOW_INSECURE_TLS` | No | Set `true` when Zulip uses a self-signed certificate |
| `ZULIP_HOST_HEADER` | No | Overrides the HTTP `Host` header (required when Zulip rejects requests with the wrong host) |
| `ZULIP_BOT_EMAIL` | Yes | Email of the Zulip bot |
| `ZULIP_BOT_API_KEY` | Yes | API key for the Zulip bot |
| `ZULIP_STREAM` | Yes | Zulip stream the bot reads from and posts to |
| `ZULIP_TOPIC` | Yes | Topic used for scheduled posts |
| `JAVA_TOOL_OPTIONS` | No | Set to `-Dsun.net.http.allowRestrictedHeaders=true` when the bot needs to send the `Host` header |

### Mode combinations

| Goal | Settings |
|------|----------|
| Scheduled posts only | `ENABLE_SCHEDULED_PUBLISHING=true`, `ENABLE_INTERACTIVE_MODE=false` |
| Interactive replies only | `ENABLE_SCHEDULED_PUBLISHING=false`, `ENABLE_INTERACTIVE_MODE=true` |
| Both at the same time | `ENABLE_SCHEDULED_PUBLISHING=true`, `ENABLE_INTERACTIVE_MODE=true` |

---

## Running

### Start

```bash
docker compose up -d --build
```

### Check logs

```bash
docker compose logs -f weather-bot-java
```

A successful scheduled post looks like:

```
INFO: Published weather update successfully
```

### Stop

```bash
docker compose down
```

### Restart after `.env` changes

```bash
docker compose down && docker compose up -d --build
```

---

## Deploy to the assignment server

### 1. Copy the project to the server

From your local machine:

```bash
rsync -av --exclude target --exclude .idea \
  weather-app-java/ deploy@192.0.2.10:~/weather-deployment-example/weather-app-java/
```

### 2. Create `.env` on the server

```bash
ssh deploy@192.0.2.10
cd ~/weather-deployment-example/weather-app-java
cat > .env <<'EOF'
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
EOF
```

### 3. Build and start

```bash
docker compose up -d --build
```

---

## Verify the bot is working

Run both checks from the server.

### Check scheduled posts

Wait up to 5 minutes (the configured interval), then query the last 10 messages in the `weather` stream:

```bash
curl -k -u "weather-bot@example.com:replace-with-zulip-bot-api-key" \
  -H "Host: 192.0.2.10" \
  "https://localhost/api/v1/messages?anchor=newest&num_before=10&num_after=0&narrow=%5B%7B%22operator%22%3A%22stream%22%2C%22operand%22%3A%22weather%22%7D%2C%7B%22operator%22%3A%22topic%22%2C%22operand%22%3A%22forecast%22%7D%5D"
```

Expected: a message from the bot with a forecast for Montreal.

### Trigger an interactive reply

Post a city name as a different user:

```bash
curl -k -u "tester@example.com:replace-with-test-user-api-key" \
  -H "Host: 192.0.2.10" \
  -X POST "https://localhost/api/v1/messages" \
  --data-urlencode "type=stream" \
  --data-urlencode "to=weather" \
  --data-urlencode "topic=forecast" \
  --data-urlencode "content=Toronto"
```

Then re-run the query from the previous step. Expected: a reply from the bot with the forecast for Toronto.

---

## Build locally (without Docker)

```bash
mvn -q -DskipTests package
```

Output: `target/weather-app-java-1.0-SNAPSHOT.jar`
