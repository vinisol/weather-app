package main

import (
	"context"
	"log"
	"time"
)

// Publisher fetches a forecast and posts it to Zulip.
type Publisher struct {
	forecast ForecastProvider
	sender   MessageSender
}

func newPublisher(forecast ForecastProvider, sender MessageSender) *Publisher {
	return &Publisher{forecast: forecast, sender: sender}
}

// publishOnce fetches a forecast for the location in cfg and sends it to the
// stream and topic in cfg.
func (p *Publisher) publishOnce(cfg *Config) error {
	msg, err := p.forecast.Forecast(cfg.WeatherLocation, cfg.OpenWeatherAPIKey)
	if err != nil {
		return err
	}
	return p.sender.Send(cfg, msg)
}

// publishForecast fetches a forecast for an explicit location and posts it to
// an explicit topic (using the stream from cfg).
func (p *Publisher) publishForecast(cfg *Config, location, topic string) error {
	msg, err := p.forecast.Forecast(location, cfg.OpenWeatherAPIKey)
	if err != nil {
		return err
	}
	return p.sender.SendTo(cfg, cfg.ZulipStream, topic, msg)
}

// runScheduled publishes on a fixed interval until ctx is cancelled.
// It publishes immediately on start, then waits for the remainder of each
// interval before publishing again — mirroring the Java elapsed-time approach.
func (p *Publisher) runScheduled(ctx context.Context, cfg *Config) {
	for {
		start := time.Now()

		if err := p.publishOnce(cfg); err != nil {
			log.Printf("publish error: %v", err)
		} else {
			log.Println("published weather update")
		}

		elapsed := time.Since(start)
		wait := cfg.PublishInterval - elapsed
		if wait < 0 {
			wait = 0
		}

		select {
		case <-ctx.Done():
			return
		case <-time.After(wait):
		}
	}
}
