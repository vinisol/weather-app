package com.weatherbot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InteractiveWeatherResponderTest {
    private Config config;
    private RecordingMessageClient messageClient;
    private WeatherPublisher weatherPublisher;
    private RecordingForecastProvider forecastProvider;
    private InteractiveWeatherResponder responder;

    @BeforeEach
    void setUp() {
        config = new Config(
                "test-key",
                "Montreal",
                java.time.Duration.ofMinutes(5),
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
        messageClient = new RecordingMessageClient();
        forecastProvider = new RecordingForecastProvider();
        weatherPublisher = new WeatherPublisher(forecastProvider, messageClient);
        responder = new InteractiveWeatherResponder(config, messageClient, weatherPublisher);
        messageClient.ownSenderEmail = "user10@example.com";
    }

    @Test
    void publishesForecastForValidStreamMessage() {
        forecastProvider.forecastForLocation = "Forecast for Toronto";

        responder.handleMessage(new ZulipMessage(
                1L,
                "stream",
                " Toronto ",
                "weather",
                "requests",
                "user@example.com"
        ), "user10@example.com");

        assertEquals("Toronto", forecastProvider.lastLocation);
        assertEquals("test-key", forecastProvider.lastApiKey);
        assertEquals("weather", messageClient.lastStream);
        assertEquals("requests", messageClient.lastTopic);
        assertEquals("Forecast for Toronto", messageClient.lastContent);
    }

    @Test
    void usesDefaultTopicWhenMessageSubjectIsBlank() {
        forecastProvider.forecastForLocation = "Forecast for Quebec";

        responder.handleMessage(new ZulipMessage(
                2L,
                "stream",
                "Quebec",
                "weather",
                " ",
                "user@example.com"
        ), "user10@example.com");

        assertEquals("forecast", messageClient.lastTopic);
    }

    @Test
    void sendsFailureReplyWhenForecastLookupFails() {
        forecastProvider.failure = new IOException("boom");

        responder.handleMessage(new ZulipMessage(
                3L,
                "stream",
                "Nowhere",
                "weather",
                "",
                "user@example.com"
        ), "user10@example.com");

        assertEquals("weather", messageClient.lastStream);
        assertEquals("forecast", messageClient.lastTopic);
        assertEquals("Could not fetch weather for \"Nowhere\". Check the location name and try again.", messageClient.lastContent);
    }

    @Test
    void ignoresMessagesOutsideConfiguredStream() {
        responder.handleMessage(new ZulipMessage(
                4L,
                "stream",
                "Toronto",
                "random",
                "requests",
                "user@example.com"
        ), "user10@example.com");

        assertNull(forecastProvider.lastLocation);
        assertNull(messageClient.lastContent);
    }

    @Test
    void ignoresMessagesSentByTheBotItself() {
        responder.handleMessage(new ZulipMessage(
                5L,
                "stream",
                "Toronto",
                "weather",
                "requests",
                "bot@example.com"
        ), "user10@example.com");

        assertNull(forecastProvider.lastLocation);
        assertNull(messageClient.lastContent);
    }

    @Test
    void ignoresMessagesSentByBotWithFetchedEmail() {
        responder.handleMessage(new ZulipMessage(
                6L,
                "stream",
                "Toronto",
                "weather",
                "requests",
                "user10@example.com"
        ), "user10@example.com");

        assertNull(forecastProvider.lastLocation);
        assertNull(messageClient.lastContent);
    }

    @Test
    void ignoresDirectMessages() {
        responder.handleMessage(new ZulipMessage(
                8L,
                "direct",
                "Toronto",
                "weather",
                "requests",
                "user@example.com"
        ), "user10@example.com");

        assertNull(forecastProvider.lastLocation);
        assertNull(messageClient.lastContent);
    }

    @Test
    void ignoresMessagesThatAreBlankAfterHtmlStripping() {
        responder.handleMessage(new ZulipMessage(
                9L,
                "stream",
                "<br/>",
                "weather",
                "requests",
                "user@example.com"
        ), "user10@example.com");

        assertNull(forecastProvider.lastLocation);
        assertNull(messageClient.lastContent);
    }

    @Test
    void stripsHtmlFromInteractiveMessageContent() {
        forecastProvider.forecastForLocation = "Forecast for Toronto";

        responder.handleMessage(new ZulipMessage(
                7L,
                "stream",
                "<p>Toronto</p>",
                "weather",
                "requests",
                "user@example.com"
        ), "user10@example.com");

        assertEquals("Toronto", forecastProvider.lastLocation);
    }

    private static final class RecordingForecastProvider implements ForecastProvider {
        private String forecastForLocation;
        private String lastLocation;
        private String lastApiKey;
        private IOException failure;

        @Override
        public String fetchFormattedForecast(Config config) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String fetchFormattedForecast(String location, String apiKey) throws IOException {
            lastLocation = location;
            lastApiKey = apiKey;
            if (failure != null) {
                throw failure;
            }
            return forecastForLocation;
        }
    }

    private static final class RecordingMessageClient implements InteractiveMessageClient {
        private String lastStream;
        private String lastTopic;
        private String lastContent;
        private String ownSenderEmail;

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

        @Override
        public String fetchOwnSenderEmail(Config config) {
            return ownSenderEmail;
        }

        @Override
        public EventQueueRegistration registerMessageQueue(Config config) {
            throw new UnsupportedOperationException();
        }

        @Override
        public EventBatch getEvents(Config config, String queueId, long lastEventId, int readTimeoutSeconds) {
            throw new UnsupportedOperationException();
        }
    }
}
