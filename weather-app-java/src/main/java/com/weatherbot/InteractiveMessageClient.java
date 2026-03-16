package com.weatherbot;

import java.io.IOException;

public interface InteractiveMessageClient extends StreamMessageSender {
    String fetchOwnSenderEmail(Config config) throws IOException;

    EventQueueRegistration registerMessageQueue(Config config) throws IOException;

    EventBatch getEvents(Config config, String queueId, long lastEventId, int readTimeoutSeconds) throws IOException;
}
