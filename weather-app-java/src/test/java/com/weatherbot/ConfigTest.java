package com.weatherbot;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfigTest {
    @Test
    void usesDefaultsForOptionalValues() {
        Config config = Config.fromMap(requiredEnvironment());

        assertEquals("Montreal", config.weatherLocation());
        assertEquals(300, config.publishInterval().getSeconds());
        assertEquals("weather", config.zulipStream());
        assertEquals("forecast", config.zulipTopic());
        assertEquals("", config.zulipHostHeader());
        assertEquals(false, config.zulipAllowInsecureTls());
    }

    @Test
    void readsProvidedValues() {
        Map<String, String> environment = requiredEnvironment();
        environment.put("WEATHER_LOCATION", "Toronto");
        environment.put("PUBLISH_INTERVAL_SECONDS", "600");
        environment.put("ZULIP_STREAM", "custom-weather");
        environment.put("ZULIP_TOPIC", "daily");
        environment.put("ZULIP_ALLOW_INSECURE_TLS", "true");
        environment.put("ZULIP_HOST_HEADER", "weather.example.com");
        environment.put("ZULIP_URL", "https://zulip/");

        Config config = Config.fromMap(environment);

        assertEquals("Toronto", config.weatherLocation());
        assertEquals(600, config.publishInterval().getSeconds());
        assertEquals("custom-weather", config.zulipStream());
        assertEquals("daily", config.zulipTopic());
        assertEquals("weather.example.com", config.zulipHostHeader());
        assertEquals(true, config.zulipAllowInsecureTls());
        assertEquals("https://zulip", config.zulipUrl());
    }

    @Test
    void failsWhenRequiredVariableIsMissing() {
        Map<String, String> environment = requiredEnvironment();
        environment.remove("ZULIP_URL");

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> Config.fromMap(environment));

        assertEquals("Missing required environment variable: ZULIP_URL", exception.getMessage());
    }

    @Test
    void failsWhenIntervalIsInvalid() {
        Map<String, String> environment = requiredEnvironment();
        environment.put("PUBLISH_INTERVAL_SECONDS", "0");

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> Config.fromMap(environment));

        assertEquals("PUBLISH_INTERVAL_SECONDS must be a positive integer, got: 0", exception.getMessage());
    }

    private static Map<String, String> requiredEnvironment() {
        Map<String, String> environment = new HashMap<>();
        environment.put("OPENWEATHER_API_KEY", "test-key");
        environment.put("ZULIP_URL", "https://zulip");
        environment.put("ZULIP_BOT_EMAIL", "user@example.com");
        environment.put("ZULIP_BOT_API_KEY", "api-key");
        return environment;
    }
}
