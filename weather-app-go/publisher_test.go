package main

import (
	"testing"
	"time"
)

// fakeForecastProvider records calls to Forecast and returns a preset result.
type fakeForecastProvider struct {
	result      string
	lastLocation string
	lastAPIKey   string
}

func (f *fakeForecastProvider) Forecast(location, apiKey string) (string, error) {
	f.lastLocation = location
	f.lastAPIKey = apiKey
	return f.result, nil
}

// fakeMessageSender records calls to Send and SendTo.
type fakeMessageSender struct {
	lastContent string
	lastStream  string
	lastTopic   string
}

func (f *fakeMessageSender) Send(_ *Config, content string) error {
	f.lastContent = content
	return nil
}

func (f *fakeMessageSender) SendTo(_ *Config, stream, topic, content string) error {
	f.lastStream = stream
	f.lastTopic = topic
	f.lastContent = content
	return nil
}

func TestPublishOnce_usesConfigLocation(t *testing.T) {
	fp := &fakeForecastProvider{result: "Forecast for Montreal"}
	ms := &fakeMessageSender{}
	pub := newPublisher(fp, ms)
	cfg := testConfig()

	if err := pub.publishOnce(cfg); err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	if fp.lastLocation != cfg.WeatherLocation {
		t.Errorf("location: got %q, want %q", fp.lastLocation, cfg.WeatherLocation)
	}
	if fp.lastAPIKey != cfg.OpenWeatherAPIKey {
		t.Errorf("apiKey: got %q, want %q", fp.lastAPIKey, cfg.OpenWeatherAPIKey)
	}
	if ms.lastContent != "Forecast for Montreal" {
		t.Errorf("content: got %q, want %q", ms.lastContent, "Forecast for Montreal")
	}
	if ms.lastStream != "" || ms.lastTopic != "" {
		t.Errorf("Send should not set stream/topic, got stream=%q topic=%q", ms.lastStream, ms.lastTopic)
	}
}

func TestPublishForecast_usesProvidedTopic(t *testing.T) {
	fp := &fakeForecastProvider{result: "Forecast for Toronto"}
	ms := &fakeMessageSender{}
	pub := newPublisher(fp, ms)
	cfg := testConfig()

	if err := pub.publishForecast(cfg, "Toronto", "requests"); err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	if fp.lastLocation != "Toronto" {
		t.Errorf("location: got %q, want %q", fp.lastLocation, "Toronto")
	}
	if fp.lastAPIKey != "test-key" {
		t.Errorf("apiKey: got %q, want %q", fp.lastAPIKey, "test-key")
	}
	if ms.lastStream != "weather" {
		t.Errorf("stream: got %q, want %q", ms.lastStream, "weather")
	}
	if ms.lastTopic != "requests" {
		t.Errorf("topic: got %q, want %q", ms.lastTopic, "requests")
	}
	if ms.lastContent != "Forecast for Toronto" {
		t.Errorf("content: got %q, want %q", ms.lastContent, "Forecast for Toronto")
	}
}

func testConfig() *Config {
	return &Config{
		OpenWeatherAPIKey:          "test-key",
		WeatherLocation:            "Montreal",
		PublishInterval:            5 * time.Minute,
		ScheduledPublishingEnabled: true,
		InteractiveModeEnabled:     true,
		ZulipURL:                   "https://zulip",
		ZulipAllowInsecureTLS:      false,
		ZulipHostHeader:            "",
		ZulipBotEmail:              "bot@example.com",
		ZulipBotAPIKey:             "zulip-key",
		ZulipStream:                "weather",
		ZulipTopic:                 "forecast",
	}
}
