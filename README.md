# weather-app

A weather bot that fetches forecasts from [OpenWeatherMap](https://openweathermap.org/) and posts them to a [Zulip](https://zulip.com/) stream.

The bot supports two modes:

- **Scheduled publishing** — posts a forecast for a configured city at a fixed interval
- **Interactive mode** — listens for messages in a Zulip stream and replies with the forecast for whatever city the user requests

Both modes run inside Docker and are toggled via environment variables.

---

## Repository layout

```
weather-app/
├── weather-app-java/   ← Reference implementation in Java (complete)
└── weather-app-go/     ← Port to Go (in progress)
```

---

## Implementations

### Java — [`weather-app-java/`](./weather-app-java)

The reference implementation. Fully working and deployable with Docker.

- Built with Java 21 and Maven
- Uses only the standard library for HTTP — no Spring, no frameworks
- Runs in Docker and connects to a configured Zulip instance
- See [`weather-app-java/README.md`](./weather-app-java/README.md) for setup and deployment instructions

### Go — [`weather-app-go/`](./weather-app-go)

A port of the Java implementation to Go. Uses only the Go standard library.

- See [`weather-app-go/README.md`](./weather-app-go/README.md) for the task breakdown and current progress

---

## Deployment

Deployment-specific hostnames, addresses, accounts, and credentials are kept
outside the repository. Configure them locally through ignored `.env` files or
your deployment platform's secret manager.

---

## Configuration

Both implementations share the same environment variable format. See [`weather-app-java/.env.example`](./weather-app-java/.env.example) for the full list of variables.

---

## Assignment

| Document | Description |
|----------|-------------|
| [`test-instructions.md`](./test-instructions.md) | Sanitized assignment requirements and stretch goals |
| [`weather-assignment-submission.md`](./weather-assignment-submission.md) | Implementation notes, architecture, and safe local verification examples |
