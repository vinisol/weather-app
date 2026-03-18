FROM golang:1.22-alpine AS build
WORKDIR /app

# Install CA certificates so the scratch image can make HTTPS calls.
RUN apk add --no-cache ca-certificates

COPY go.mod *.go ./
RUN CGO_ENABLED=0 GOOS=linux go build -ldflags="-s -w" -o weather-bot .

FROM scratch
COPY --from=build /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/
COPY --from=build /app/weather-bot /weather-bot
ENTRYPOINT ["/weather-bot"]
