package com.weatherbot;

import java.util.logging.Level;
import java.util.logging.Logger;

public final class InteractiveWeatherResponder implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(InteractiveWeatherResponder.class.getName());

    private final Config config;
    private final InteractiveMessageClient messageClient;
    private final WeatherPublisher weatherPublisher;

    public InteractiveWeatherResponder(Config config, InteractiveMessageClient messageClient, WeatherPublisher weatherPublisher) {
        this.config = config;
        this.messageClient = messageClient;
        this.weatherPublisher = weatherPublisher;
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                listenForMessages();
            } catch (Exception exception) {
                LOGGER.log(Level.WARNING, "Interactive listener failed; retrying shortly", exception);
                sleepQuietly(5_000);
            }
        }
    }

    private void listenForMessages() throws Exception {
        String selfEmail = messageClient.fetchOwnSenderEmail(config);
        EventQueueRegistration registration = messageClient.registerMessageQueue(config);
        long lastEventId = registration.lastEventId();
        int readTimeoutSeconds = Math.max(registration.longPollTimeoutSeconds(), 90);

        LOGGER.info(() -> "Interactive mode enabled; listening for weather requests as " + selfEmail);

        while (!Thread.currentThread().isInterrupted()) {
            EventBatch batch = messageClient.getEvents(config, registration.queueId(), lastEventId, readTimeoutSeconds);
            lastEventId = batch.lastEventId();

            for (MessageEvent event : batch.events()) {
                if (!"message".equals(event.type()) || event.message() == null) {
                    continue;
                }
                handleMessage(event.message(), selfEmail);
            }
        }
    }

    void handleMessage(ZulipMessage message, String selfEmail) {
        if (shouldIgnore(message, selfEmail)) {
            return;
        }

        String location = stripHtml(message.content());
        if (location.isBlank()) {
            return;
        }
        String topic = resolveTopic(message.subject());

        try {
            weatherPublisher.publishForecastForLocation(config, location, topic);
            LOGGER.info(() -> "Responded to interactive weather request for location=" + location + " topic=" + topic);
        } catch (Exception exception) {
            LOGGER.log(Level.WARNING, "Failed to respond to interactive weather request for location=" + location, exception);
            try {
                messageClient.sendStreamMessage(
                        config,
                        config.zulipStream(),
                        topic,
                        failureMessage(location)
                );
            } catch (Exception replyException) {
                LOGGER.log(Level.WARNING, "Failed to send error reply", replyException);
            }
        }
    }

    private boolean shouldIgnore(ZulipMessage message, String selfEmail) {
        return !"stream".equals(message.type())
                || !config.zulipStream().equals(message.displayRecipient())
                || isOwnMessage(message.senderEmail(), selfEmail)
                || message.content() == null
                || message.content().isBlank();
    }

    private String resolveTopic(String subject) {
        return subject == null || subject.isBlank() ? config.zulipTopic() : subject.trim();
    }

    private static String failureMessage(String location) {
        return "Could not fetch weather for \"" + location + "\". Check the location name and try again.";
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean isOwnMessage(String senderEmail, String selfEmail) {
        if (senderEmail == null) {
            return false;
        }
        return senderEmail.equals(selfEmail) || senderEmail.equals(config.zulipBotEmail());
    }

    private static String stripHtml(String content) {
        return content.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").trim();
    }
}
