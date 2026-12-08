package main

import (
	"testing"
	"time"
)

func baseEnv() map[string]string {
	return map[string]string{
		"OPENWEATHER_API_KEY": "test-key",
		"ZULIP_URL":           "https://zulip",
		"ZULIP_BOT_EMAIL":     "bot@example.com",
		"ZULIP_BOT_API_KEY":   "bot-key",
	}
}

func lookup(m map[string]string) func(string) string {
	return func(key string) string { return m[key] }
}

func TestLoadConfig_defaults(t *testing.T) {
	cfg, err := loadConfig(lookup(baseEnv()))
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	if cfg.OpenWeatherAPIKey != "test-key" {
		t.Errorf("OpenWeatherAPIKey: got %q", cfg.OpenWeatherAPIKey)
	}
	if cfg.WeatherLocation != "Montreal" {
		t.Errorf("WeatherLocation: got %q, want Montreal", cfg.WeatherLocation)
	}
	if cfg.PublishInterval != 300*time.Second {
		t.Errorf("PublishInterval: got %v, want 300s", cfg.PublishInterval)
	}
	if !cfg.ScheduledPublishingEnabled {
		t.Error("ScheduledPublishingEnabled: want true")
	}
	if cfg.InteractiveModeEnabled {
		t.Error("InteractiveModeEnabled: want false")
	}
	if cfg.ZulipURL != "https://zulip" {
		t.Errorf("ZulipURL: got %q", cfg.ZulipURL)
	}
	if cfg.ZulipAllowInsecureTLS {
		t.Error("ZulipAllowInsecureTLS: want false")
	}
	if cfg.ZulipHostHeader != "" {
		t.Errorf("ZulipHostHeader: got %q, want empty", cfg.ZulipHostHeader)
	}
	if cfg.ZulipStream != "weather" {
		t.Errorf("ZulipStream: got %q, want weather", cfg.ZulipStream)
	}
	if cfg.ZulipTopic != "forecast" {
		t.Errorf("ZulipTopic: got %q, want forecast", cfg.ZulipTopic)
	}
}

func TestLoadConfig_overrides(t *testing.T) {
	env := map[string]string{
		"OPENWEATHER_API_KEY":         "my-key",
		"WEATHER_LOCATION":            "Toronto",
		"PUBLISH_INTERVAL_SECONDS":    "60",
		"ENABLE_SCHEDULED_PUBLISHING": "false",
		"ENABLE_INTERACTIVE_MODE":     "true",
		"ZULIP_URL":                   "https://my-zulip/",
		"ZULIP_ALLOW_INSECURE_TLS":    "true",
		"ZULIP_HOST_HEADER":           "weather.example.com",
		"ZULIP_BOT_EMAIL":             "mybot@example.com",
		"ZULIP_BOT_API_KEY":           "my-bot-key",
		"ZULIP_STREAM":                "alerts",
		"ZULIP_TOPIC":                 "weather",
	}

	cfg, err := loadConfig(lookup(env))
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	if cfg.WeatherLocation != "Toronto" {
		t.Errorf("WeatherLocation: got %q", cfg.WeatherLocation)
	}
	if cfg.PublishInterval != 60*time.Second {
		t.Errorf("PublishInterval: got %v", cfg.PublishInterval)
	}
	if cfg.ScheduledPublishingEnabled {
		t.Error("ScheduledPublishingEnabled: want false")
	}
	if !cfg.InteractiveModeEnabled {
		t.Error("InteractiveModeEnabled: want true")
	}
	if cfg.ZulipURL != "https://my-zulip" {
		t.Errorf("ZulipURL: got %q, want trailing slash stripped", cfg.ZulipURL)
	}
	if !cfg.ZulipAllowInsecureTLS {
		t.Error("ZulipAllowInsecureTLS: want true")
	}
	if cfg.ZulipHostHeader != "weather.example.com" {
		t.Errorf("ZulipHostHeader: got %q", cfg.ZulipHostHeader)
	}
	if cfg.ZulipStream != "alerts" {
		t.Errorf("ZulipStream: got %q", cfg.ZulipStream)
	}
	if cfg.ZulipTopic != "weather" {
		t.Errorf("ZulipTopic: got %q", cfg.ZulipTopic)
	}
}

func TestLoadConfig_missingRequired(t *testing.T) {
	required := []string{
		"OPENWEATHER_API_KEY",
		"ZULIP_URL",
		"ZULIP_BOT_EMAIL",
		"ZULIP_BOT_API_KEY",
	}
	for _, missing := range required {
		t.Run(missing, func(t *testing.T) {
			env := baseEnv()
			delete(env, missing)
			_, err := loadConfig(lookup(env))
			if err == nil {
				t.Errorf("expected error for missing %s", missing)
			}
		})
	}
}

func TestLoadConfig_invalidInterval(t *testing.T) {
	cases := []string{"abc", "0", "-5"}
	for _, v := range cases {
		t.Run(v, func(t *testing.T) {
			env := baseEnv()
			env["PUBLISH_INTERVAL_SECONDS"] = v
			_, err := loadConfig(lookup(env))
			if err == nil {
				t.Errorf("expected error for interval %q", v)
			}
		})
	}
}
