# Weather Bot Assignment Guide

This guide is the practical version.

It is based on what actually worked on the server.

It covers:

1. Zulip installation with Docker
2. Zulip setup with CLI commands when the UI flow is unreliable
3. a working Java version of item 5
4. a Docker Compose setup for item 6
5. the path to later rebuild the same app in Go

## Assignment Goal

The assignment requires:

- Zulip running on the server with Docker
- an app that reads weather forecast data from OpenWeather
- periodic posting to a topic in the `weather` stream in Zulip
- configuration for location and frequency
- the app running in a Docker container
- a Docker Compose file managing the stack

The official assignment asks for Go.

The recommended path here is:

1. make it work in Java first
2. keep the behavior and configuration simple
3. rebuild the same thing in Go afterward

## Deployment Details

The SSH user, hostname, and deployment root are supplied out of band. Export
`DEPLOY_USER`, `DEPLOY_HOST`, and `DEPLOY_ROOT` locally before following the
commands below.

Main directories used on the server:

```text
${DEPLOY_ROOT}/
${DEPLOY_ROOT}/zulip/
${DEPLOY_ROOT}/weather-app-java/
${DEPLOY_ROOT}/go/
```

## Phase 1: Server and Docker

### Step 1: Connect to the server

From your laptop:

```bash
ssh -i ~/.ssh/<your-key> "${DEPLOY_USER}@${DEPLOY_HOST}"
```

### Step 2: Verify sudo access

```bash
sudo whoami
```

Expected:

```text
root
```

### Step 3: Verify Docker

```bash
docker --version
docker compose version
```

If Docker is missing, install it using Docker’s official Ubuntu instructions before continuing.

### Step 4: Create the working directory

```bash
mkdir -p "$DEPLOY_ROOT"
cd "$DEPLOY_ROOT"
mkdir -p weather-app-java go
```

## Phase 2: Install Zulip

### Step 5: Clone the official Zulip Docker repository

If `git` is missing:

```bash
sudo apt update
sudo apt install -y git
```

Clone:

```bash
cd "$DEPLOY_ROOT"
git clone https://github.com/zulip/docker-zulip.git zulip
cd zulip
```

### Step 6: Create the Zulip secrets file

Create `zulip/.env`:

```bash
cd "$DEPLOY_ROOT/zulip"
cat > .env <<'EOF'
ZULIP__POSTGRES_PASSWORD=replace-with-random-value-1
ZULIP__MEMCACHED_PASSWORD=replace-with-random-value-2
ZULIP__RABBITMQ_PASSWORD=replace-with-random-value-3
ZULIP__REDIS_PASSWORD=replace-with-random-value-4
ZULIP__SECRET_KEY=replace-with-a-long-random-value-5
ZULIP__EMAIL_PASSWORD=
EOF
```

Use random strings for those values.

If `openssl` is available:

```bash
openssl rand -hex 24
openssl rand -hex 24
openssl rand -hex 24
openssl rand -hex 24
openssl rand -hex 48
```

### Step 7: Edit Zulip settings

Open:

```bash
vi "$DEPLOY_ROOT/zulip/compose.override.yaml"
```

Set the Zulip service environment like this:

```yaml
services:
  zulip:
    environment:
      SETTING_EXTERNAL_HOST: "weather.example.com"
      SETTING_ZULIP_ADMINISTRATOR: "admin@example.com"
      CERTIFICATES: "self-signed"
      SETTING_FAKE_EMAIL_DOMAIN: "example.com"
```

Important:

- `SETTING_FAKE_EMAIL_DOMAIN` is required because the server uses a raw IP instead of a real hostname
- without it, Zulip user creation can fail

### Step 8: Initialize Zulip

```bash
cd "$DEPLOY_ROOT/zulip"
docker compose pull
docker compose run --rm zulip app:init
docker compose up zulip --wait
docker compose ps
```

Expected:

- the Zulip container is running
- health status is good

## Phase 3: Create the Zulip Organization and Admin User

The browser flow for creating the organization was unreliable on this server.

Use the CLI instead.

### Step 9: Create the organization

Run:

```bash
cd "$DEPLOY_ROOT/zulip"
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py create_realm --string-id '' --password 'ChooseAStrongPasswordHere123' 'Example Organization' 'admin@example.com' 'Example Admin'"
```

### Step 10: Verify the organization exists

```bash
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py list_realms"
```

Expected result includes something like:

```text
2     ''    Example Organization    https://weather.example.com
```

### Step 11: Make sure the user is an owner

Check:

```bash
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py show_admins -r 2"
```

If needed, promote the user:

```bash
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py change_user_role -r 2 'admin@example.com' owner"
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py show_admins -r 2"
```

Do not continue until your user is shown as `[owner]`.

## Phase 4: Create the Stream and Get API Credentials

### Step 12: Create the `weather` stream

Create it with the CLI:

```bash
cd "$DEPLOY_ROOT/zulip"
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py create_stream weather -r 2"
```

Verify:

```bash
docker compose exec zulip su zulip -c "/home/zulip/deployments/current/manage.py shell -c \"from zerver.models import Stream; print(list(Stream.objects.filter(name='weather').values_list('id','name')))\""
```

Expected:

```text
[(..., 'weather')]
```

### Step 13: Create dedicated bot credentials

Create a dedicated Zulip bot through the Zulip administration UI. Keep the API
key in an ignored `.env` file or your deployment platform's secret manager; do
not reuse an administrator account and do not print or commit the key.

The repository should contain placeholders only:

```text
ZULIP_BOT_EMAIL=weather-bot@example.com
ZULIP_BOT_API_KEY=replace-with-zulip-bot-api-key
```

### Step 14: Verify Zulip posting manually

Run this from the server:

```bash
curl --user "$ZULIP_BOT_EMAIL" \
  -H "Host: $ZULIP_HOST_HEADER" \
  -X POST "https://localhost/api/v1/messages" \
  --data-urlencode "type=stream" \
  --data-urlencode "to=weather" \
  --data-urlencode "topic=forecast" \
  --data-urlencode "content=Test message from curl"
```

Expected:

```json
{"result":"success","msg":"","id":...}
```

This proves:

- the stream exists
- the credentials are valid
- the Host header workaround is correct
- topic `forecast` will be created automatically when the first message is posted

## Phase 5: Java Implementation

### Step 15: Copy the Java project to the server

From your laptop:

```bash
rsync -av --exclude target --exclude .idea weather-app-java/ "${DEPLOY_USER}@${DEPLOY_HOST}:${DEPLOY_PATH}/"
```

If you prefer, `scp -r` also works.

### Step 16: What the Java app does

The Java project in `weather-app-java/` does this:

- reads forecast data from OpenWeather
- formats a short forecast message
- posts the message to Zulip
- sleeps for a configurable interval
- repeats forever

Important configuration:

- `WEATHER_LOCATION`
- `PUBLISH_INTERVAL_SECONDS`
- `ZULIP_URL`
- `ZULIP_ALLOW_INSECURE_TLS`
- `ZULIP_HOST_HEADER`
- `ZULIP_BOT_EMAIL`
- `ZULIP_BOT_API_KEY`

### Step 17: Create the Java `.env` file on the server

On the server:

```bash
cd "$DEPLOY_ROOT/weather-app-java"
cat > .env <<'EOF'
OPENWEATHER_API_KEY=replace-with-openweather-api-key
WEATHER_LOCATION=Montreal
PUBLISH_INTERVAL_SECONDS=300
ZULIP_URL=https://zulip
ZULIP_ALLOW_INSECURE_TLS=false
ZULIP_HOST_HEADER=weather.example.com
ZULIP_BOT_EMAIL=weather-bot@example.com
ZULIP_BOT_API_KEY=replace-with-zulip-bot-api-key
ZULIP_STREAM=weather
ZULIP_TOPIC=forecast
JAVA_TOOL_OPTIONS=-Dsun.net.http.allowRestrictedHeaders=true
EOF
```

Why these values are required:

- `https://zulip` uses the internal Docker network
- keep `ZULIP_ALLOW_INSECURE_TLS=false`; trust the deployment's CA explicitly
- `ZULIP_HOST_HEADER` must match the deployment host configured for Zulip
- `JAVA_TOOL_OPTIONS=-Dsun.net.http.allowRestrictedHeaders=true` is required so Java is allowed to send the `Host` header

### Step 18: Run the Java app in Docker

From the server:

```bash
cd "$DEPLOY_ROOT/weather-app-java"
docker compose up -d --build
docker compose logs -f weather-bot-java
```

Expected log:

```text
INFO: Published weather update successfully
```

### Step 19: Verify the Java message in Zulip

Use the API:

```bash
curl --user "$ZULIP_BOT_EMAIL" \
  -H "Host: $ZULIP_HOST_HEADER" \
  "https://localhost/api/v1/messages?anchor=newest&num_before=10&num_after=0&narrow=%5B%7B%22operator%22%3A%22stream%22%2C%22operand%22%3A%22weather%22%7D%2C%7B%22operator%22%3A%22topic%22%2C%22operand%22%3A%22forecast%22%7D%5D"
```

Expected:

- one message from `curl`
- one message from `Java`

That confirms the Java version satisfies the same behavior required by item 5.

## Phase 6: Docker Compose Requirement

### Step 20: Java Compose file

The Java project already includes:

- `weather-app-java/docker-compose.yml`

That file runs the Java app container and attaches it to the external Docker network created by the Zulip stack:

```yaml
services:
  weather-bot-java:
    build: .
    image: weather-bot-java:latest
    restart: unless-stopped
    env_file:
      - .env
    networks:
      - zulip_stack

networks:
  zulip_stack:
    external: true
    name: zulip_default
```

This satisfies item 6 for the Java version.

## Phase 7: Rebuild in Go Later

### Step 21: Keep the Go version behavior identical

When you rebuild this in Go, keep:

- the same env var names
- the same OpenWeather forecast endpoint
- the same Zulip message format
- the same periodic loop
- the same Host-header/TLS approach if you keep the same Zulip server config

That will make the Go implementation straightforward.

## Final Checklist

Before moving on to Go, confirm all of this:

- Zulip is installed and running
- the configured Zulip realm exists
- your admin user is an owner
- the `weather` stream exists
- the dedicated bot API key works
- manual `curl` posting works
- the Java app builds in Docker
- the Java app posts successfully to Zulip
- location is configurable
- interval is configurable
- Docker Compose starts the Java app container
