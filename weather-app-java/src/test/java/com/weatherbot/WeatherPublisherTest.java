package com.weatherbot;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WeatherPublisherTest {
    @Test
    void publishOnceUsesConfiguredLocationAndDefaultDestination() throws IOException, InterruptedException {
        RecordingForecastProvider forecastProvider = new RecordingForecastProvider();
        forecastProvider.forecastForConfig = "Forecast for Montreal";
        RecordingMessageSender messageSender = new RecordingMessageSender();
        WeatherPublisher publisher = new WeatherPublisher(forecastProvider, messageSender);

        Config config = config();
        publisher.publishOnce(config);

        assertEquals(config, forecastProvider.lastConfig);
        assertEquals("Forecast for Montreal", messageSender.lastContent);
        assertNull(messageSender.lastStream);
        assertNull(messageSender.lastTopic);
    }

    @Test
    void publishForecastForLocationUsesProvidedTopic() throws IOException, InterruptedException {
        RecordingForecastProvider forecastProvider = new RecordingForecastProvider();
        forecastProvider.forecastForLocation = "Forecast for Toronto";
        RecordingMessageSender messageSender = new RecordingMessageSender();
        WeatherPublisher publisher = new WeatherPublisher(forecastProvider, messageSender);

        Config config = config();
        publisher.publishForecastForLocation(config, "Toronto", "requests");

        assertEquals("Toronto", forecastProvider.lastLocation);
        assertEquals("test-key", forecastProvider.lastApiKey);
        assertEquals("weather", messageSender.lastStream);
        assertEquals("requests", messageSender.lastTopic);
        assertEquals("Forecast for Toronto", messageSender.lastContent);
    }

    private static Config config() {
        return new Config(
                "test-key",
                "Montreal",
                Duration.ofMinutes(5),
                true,
                true,
                "https://zulip",
                false,
                "",
                "bot@example.com",
                "zulip-key",
                "weather",
                "forecast"
        );
    }

    private static final class RecordingForecastProvider implements ForecastProvider {
        private Config lastConfig;
        private String lastLocation;
        private String lastApiKey;
        private String forecastForConfig;
        private String forecastForLocation;

        @Override
        public String fetchFormattedForecast(Config config) {
            lastConfig = config;
            return forecastForConfig;
        }

        @Override
        public String fetchFormattedForecast(String location, String apiKey) {
            lastLocation = location;
            lastApiKey = apiKey;
            return forecastForLocation;
        }
    }

    private static final class RecordingMessageSender implements StreamMessageSender {
        private String lastStream;
        private String lastTopic;
        private String lastContent;

        @Override
        public void sendStreamMessage(Config config, String content) {
            lastContent = content;
        }

        @Override
        public void sendStreamMessage(Config config, String stream, String topic, String content) {
            lastStream = stream;
            lastTopic = topic;
            lastContent = content;
        }
    }
}
