package main

import (
	"context"
	"log"
	"os"
	"os/signal"
	"syscall"
)

func main() {
	cfg, err := LoadConfig()
	if err != nil {
		log.Fatalf("config error: %v", err)
	}

	log.Printf("starting weather bot: %s", cfg.startupSummary())

	if !cfg.ScheduledPublishingEnabled && !cfg.InteractiveModeEnabled {
		log.Println("both modes disabled, exiting")
		return
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	if cfg.InteractiveModeEnabled {
		// TODO (task 6): go newResponder(cfg, ...).run(ctx)
	}

	if cfg.ScheduledPublishingEnabled {
		// TODO (task 3): newPublisher(...).runScheduled(ctx, cfg)
	}

	<-ctx.Done()
	log.Println("shutting down")
}
