package main

import (
	"fmt"
	"os"
	"strconv"
	"strings"
	"time"
)

type Config struct {
	OpenWeatherAPIKey          string
	WeatherLocation            string
	PublishInterval            time.Duration
	ScheduledPublishingEnabled bool
	InteractiveModeEnabled     bool
	ZulipURL                   string
	ZulipAllowInsecureTLS      bool
	ZulipHostHeader            string
	ZulipBotEmail              string
	ZulipBotAPIKey             string
	ZulipStream                string
	ZulipTopic                 string
}

func LoadConfig() (*Config, error) {
	return loadConfig(os.Getenv)
}

func loadConfig(getenv func(string) string) (*Config, error) {
	apiKey, err := require(getenv, "OPENWEATHER_API_KEY")
	if err != nil {
		return nil, err
	}
	zulipURL, err := require(getenv, "ZULIP_URL")
	if err != nil {
		return nil, err
	}
	botEmail, err := require(getenv, "ZULIP_BOT_EMAIL")
	if err != nil {
		return nil, err
	}
	botAPIKey, err := require(getenv, "ZULIP_BOT_API_KEY")
	if err != nil {
		return nil, err
	}

	interval, err := parseInterval(getenvOrDefault(getenv, "PUBLISH_INTERVAL_SECONDS", "300"))
	if err != nil {
		return nil, err
	}

	return &Config{
		OpenWeatherAPIKey:          apiKey,
		WeatherLocation:            getenvOrDefault(getenv, "WEATHER_LOCATION", "Montreal"),
		PublishInterval:            interval,
		ScheduledPublishingEnabled: parseBool(getenvOrDefault(getenv, "ENABLE_SCHEDULED_PUBLISHING", "true")),
		InteractiveModeEnabled:     parseBool(getenvOrDefault(getenv, "ENABLE_INTERACTIVE_MODE", "false")),
		ZulipURL:                   strings.TrimRight(zulipURL, "/"),
		ZulipAllowInsecureTLS:      parseBool(getenvOrDefault(getenv, "ZULIP_ALLOW_INSECURE_TLS", "false")),
		ZulipHostHeader:            getenvOrDefault(getenv, "ZULIP_HOST_HEADER", ""),
		ZulipBotEmail:              botEmail,
		ZulipBotAPIKey:             botAPIKey,
		ZulipStream:                getenvOrDefault(getenv, "ZULIP_STREAM", "weather"),
		ZulipTopic:                 getenvOrDefault(getenv, "ZULIP_TOPIC", "forecast"),
	}, nil
}

func require(getenv func(string) string, name string) (string, error) {
	v := strings.TrimSpace(getenv(name))
	if v == "" {
		return "", fmt.Errorf("missing required environment variable: %s", name)
	}
	return v, nil
}

func getenvOrDefault(getenv func(string) string, name, def string) string {
	v := strings.TrimSpace(getenv(name))
	if v == "" {
		return def
	}
	return v
}

func parseInterval(s string) (time.Duration, error) {
	n, err := strconv.Atoi(strings.TrimSpace(s))
	if err != nil || n <= 0 {
		return 0, fmt.Errorf("PUBLISH_INTERVAL_SECONDS must be a positive integer, got: %s", s)
	}
	return time.Duration(n) * time.Second, nil
}

func parseBool(s string) bool {
	return strings.EqualFold(strings.TrimSpace(s), "true")
}

func (c *Config) startupSummary() string {
	return fmt.Sprintf(
		"location=%s scheduled=%v intervalSeconds=%d interactive=%v stream=%s topic=%s zulipUrl=%s",
		c.WeatherLocation,
		c.ScheduledPublishingEnabled,
		int(c.PublishInterval.Seconds()),
		c.InteractiveModeEnabled,
		c.ZulipStream,
		c.ZulipTopic,
		c.ZulipURL,
	)
}
