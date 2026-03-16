package com.weatherbot;

import java.time.Duration;
import java.time.Instant;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Main {
    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    private Main() {}

    public static void main(String[] args) throws InterruptedException {
        Config config = Config.fromEnvironment();
        ZulipClient zulipClient = new ZulipClient();
        WeatherPublisher publisher = new WeatherPublisher(new OpenWeatherClient(), zulipClient);

        LOGGER.info(() -> "Starting weather publisher with " + config.startupSummary());

        if (!config.scheduledPublishingEnabled() && !config.interactiveModeEnabled()) {
            LOGGER.warning("Both scheduled publishing and interactive mode are disabled; exiting");
            return;
        }

        if (config.interactiveModeEnabled()) {
            Thread listenerThread = new Thread(new InteractiveWeatherResponder(config, zulipClient, publisher), "interactive-weather-responder");
            listenerThread.setDaemon(false);
            listenerThread.start();
        }

        if (config.scheduledPublishingEnabled()) {
            runScheduledPublisher(config, publisher);
            return;
        }

        // The non-daemon interactive listener thread keeps the JVM alive.
    }

    private static void runScheduledPublisher(Config config, WeatherPublisher publisher) throws InterruptedException {
        while (true) {
            Instant startedAt = Instant.now();
            try {
                publisher.publishOnce(config);
                LOGGER.info("Published weather update successfully");
            } catch (Exception exception) {
                LOGGER.log(Level.SEVERE, "Failed to publish weather update", exception);
            }

            sleepUntilNextRun(config.publishInterval(), startedAt);
        }
    }

    private static void sleepUntilNextRun(Duration interval, Instant startedAt) throws InterruptedException {
        Duration elapsed = Duration.between(startedAt, Instant.now());
        Duration sleepDuration = elapsed.compareTo(interval) >= 0 ? Duration.ZERO : interval.minus(elapsed);
        Thread.sleep(sleepDuration.toMillis());
    }
}
