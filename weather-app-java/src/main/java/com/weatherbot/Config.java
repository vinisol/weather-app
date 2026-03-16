package com.weatherbot;

import java.time.Duration;
import java.util.Map;
import java.util.Locale;

public record Config(
        String openWeatherApiKey,
        String weatherLocation,
        Duration publishInterval,
        boolean scheduledPublishingEnabled,
        boolean interactiveModeEnabled,
        String zulipUrl,
        boolean zulipAllowInsecureTls,
        String zulipHostHeader,
        String zulipBotEmail,
        String zulipBotApiKey,
        String zulipStream,
        String zulipTopic
) {
    public static Config fromEnvironment() {
        return fromMap(System.getenv());
    }

    static Config fromMap(Map<String, String> environment) {
        String apiKey = require(environment, "OPENWEATHER_API_KEY");
        String location = getenvOrDefault(environment, "WEATHER_LOCATION", "Montreal");
        Duration interval = Duration.ofSeconds(parsePositiveLong(getenvOrDefault(environment, "PUBLISH_INTERVAL_SECONDS", "300")));
        boolean scheduledPublishingEnabled = Boolean.parseBoolean(getenvOrDefault(environment, "ENABLE_SCHEDULED_PUBLISHING", "true"));
        boolean interactiveModeEnabled = Boolean.parseBoolean(getenvOrDefault(environment, "ENABLE_INTERACTIVE_MODE", "false"));
        String zulipUrl = require(environment, "ZULIP_URL");
        boolean zulipAllowInsecureTls = Boolean.parseBoolean(getenvOrDefault(environment, "ZULIP_ALLOW_INSECURE_TLS", "false"));
        String zulipHostHeader = getenvOrDefault(environment, "ZULIP_HOST_HEADER", "");
        String zulipBotEmail = require(environment, "ZULIP_BOT_EMAIL");
        String zulipBotApiKey = require(environment, "ZULIP_BOT_API_KEY");
        String zulipStream = getenvOrDefault(environment, "ZULIP_STREAM", "weather");
        String zulipTopic = getenvOrDefault(environment, "ZULIP_TOPIC", "forecast");

        return new Config(
                apiKey,
                location,
                interval,
                scheduledPublishingEnabled,
                interactiveModeEnabled,
                stripTrailingSlash(zulipUrl),
                zulipAllowInsecureTls,
                zulipHostHeader,
                zulipBotEmail,
                zulipBotApiKey,
                zulipStream,
                zulipTopic
        );
    }

    private static String require(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + name);
        }
        return value;
    }

    private static String getenvOrDefault(Map<String, String> environment, String name, String defaultValue) {
        String value = environment.get(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static long parsePositiveLong(String rawValue) {
        long value;
        try {
            value = Long.parseLong(rawValue.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("PUBLISH_INTERVAL_SECONDS must be a positive integer, got: " + rawValue, exception);
        }
        if (value <= 0) {
            throw new IllegalStateException("PUBLISH_INTERVAL_SECONDS must be a positive integer, got: " + rawValue);
        }
        return value;
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    public String startupSummary() {
        return String.format(
                Locale.ROOT,
                "location=%s scheduled=%b intervalSeconds=%d interactive=%b stream=%s topic=%s zulipUrl=%s",
                weatherLocation,
                scheduledPublishingEnabled,
                publishInterval.getSeconds(),
                interactiveModeEnabled,
                zulipStream,
                zulipTopic,
                zulipUrl
        );
    }
}
