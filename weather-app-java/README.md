# weather-app-java

Java implementation of assignment items 5 and 6.

It does this:

- reads forecast data from OpenWeather
- posts the forecast to Zulip stream `weather`, topic `forecast`
- runs on a configurable interval
- runs inside Docker
- includes a Docker Compose file

## Project Files

Main source files:

- [`Config.java`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/src/main/java/com/weatherbot/Config.java)
- [`OpenWeatherClient.java`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/src/main/java/com/weatherbot/OpenWeatherClient.java)
- [`ZulipClient.java`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/src/main/java/com/weatherbot/ZulipClient.java)
- [`WeatherPublisher.java`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/src/main/java/com/weatherbot/WeatherPublisher.java)
- [`Main.java`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/src/main/java/com/weatherbot/Main.java)

Runtime files:

- [`Dockerfile`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/Dockerfile)
- [`docker-compose.yml`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/docker-compose.yml)
- [`.env.example`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/.env.example)

## Environment Variables

The app reads:

```text
OPENWEATHER_API_KEY
WEATHER_LOCATION
PUBLISH_INTERVAL_SECONDS
ENABLE_SCHEDULED_PUBLISHING
ENABLE_INTERACTIVE_MODE
ZULIP_URL
ZULIP_ALLOW_INSECURE_TLS
ZULIP_HOST_HEADER
ZULIP_BOT_EMAIL
ZULIP_BOT_API_KEY
ZULIP_STREAM
ZULIP_TOPIC
```

Meaning:

- `OPENWEATHER_API_KEY`: OpenWeather API key
- `WEATHER_LOCATION`: city name, for example `Montreal`
- `PUBLISH_INTERVAL_SECONDS`: how often to post
- `ENABLE_SCHEDULED_PUBLISHING`: `true` to keep periodic forecast publishing enabled
- `ENABLE_INTERACTIVE_MODE`: `true` to listen for stream messages and reply with forecasts for requested locations
- `ZULIP_URL`: base URL used by the container to reach Zulip
- `ZULIP_ALLOW_INSECURE_TLS`: `true` when Zulip uses a self-signed cert
- `ZULIP_HOST_HEADER`: required because Zulip is configured for `192.0.2.10`
- `ZULIP_BOT_EMAIL`: Zulip posting identity
- `ZULIP_BOT_API_KEY`: API key for that identity
- `ZULIP_STREAM`: stream name
- `ZULIP_TOPIC`: topic name

## Working Server Configuration

For the current assignment server, the working `.env` was:

```text
OPENWEATHER_API_KEY=replace-with-openweather-api-key
WEATHER_LOCATION=Montreal
PUBLISH_INTERVAL_SECONDS=300
ENABLE_SCHEDULED_PUBLISHING=true
ENABLE_INTERACTIVE_MODE=false
ZULIP_URL=https://zulip
ZULIP_ALLOW_INSECURE_TLS=true
ZULIP_HOST_HEADER=192.0.2.10
ZULIP_BOT_EMAIL=weather-bot@example.com
ZULIP_BOT_API_KEY=replace-with-zulip-bot-api-key
ZULIP_STREAM=weather
ZULIP_TOPIC=forecast
JAVA_TOOL_OPTIONS=-Dsun.net.http.allowRestrictedHeaders=true
```

Notes:

- `https://zulip` uses the internal Docker network
- `ZULIP_ALLOW_INSECURE_TLS=true` is required for the self-signed cert
- `ZULIP_HOST_HEADER=192.0.2.10` is required because Zulip rejects requests with the wrong host
- `JAVA_TOOL_OPTIONS=-Dsun.net.http.allowRestrictedHeaders=true` is required so Java can send the `Host` header
- Use `ENABLE_SCHEDULED_PUBLISHING=false` and `ENABLE_INTERACTIVE_MODE=true` for the interactive-only stretch goal
- Use both flags as `true` if you want scheduled publishing and interactive replies at the same time

## Deploy on the Server

### 1. Copy the project

From your laptop:

```bash
rsync -av --exclude target --exclude .idea /Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/ deploy@192.0.2.10:~/weather-deployment-example/weather-app-java/
```

### 2. Create `.env`

On the server:

```bash
cd ~/weather-deployment-example/weather-app-java
cat > .env <<'EOF'
OPENWEATHER_API_KEY=replace-with-openweather-api-key
WEATHER_LOCATION=Montreal
PUBLISH_INTERVAL_SECONDS=300
ENABLE_SCHEDULED_PUBLISHING=true
ENABLE_INTERACTIVE_MODE=false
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

For the stretch-goal interactive mode on the server, change these values in `.env`:

```text
ENABLE_SCHEDULED_PUBLISHING=false
ENABLE_INTERACTIVE_MODE=true
```

Or keep both behaviors enabled:

```text
ENABLE_SCHEDULED_PUBLISHING=true
ENABLE_INTERACTIVE_MODE=true
```

### 3. Run the Java app in Docker

```bash
cd ~/weather-deployment-example/weather-app-java
docker compose up -d --build
```

### 4. Check logs

```bash
docker compose logs -f weather-bot-java
```

Success looks like:

```text
INFO: Published weather update successfully
```

## Verify the Posted Message

Run this on the server:

```bash
curl -k -u "weather-bot@example.com:replace-with-zulip-bot-api-key" \
  -H "Host: 192.0.2.10" \
  "https://localhost/api/v1/messages?anchor=newest&num_before=10&num_after=0&narrow=%5B%7B%22operator%22%3A%22stream%22%2C%22operand%22%3A%22weather%22%7D%2C%7B%22operator%22%3A%22topic%22%2C%22operand%22%3A%22forecast%22%7D%5D"
```

Expected:

- one manual `curl` test message
- one `Java` message with the weather forecast

## Docker Compose

This project includes:

- [`docker-compose.yml`](/Users/viniciuscarvalho/dev/repos/weather-app/weather-app-java/docker-compose.yml)

It expects:

- Zulip already running from the official Docker Compose setup
- Docker network `zulip_default` already created by Zulip
- a real `.env` file in this directory

Start:

```bash
docker compose up -d --build
```

Stop:

```bash
docker compose down
```

## Local Packaging

If you want to build locally:

```bash
mvn -q -DskipTests package
```

The app produces:

```text
target/weather-app-java-1.0-SNAPSHOT.jar
```
