package com.weatherbot;

public record EventQueueRegistration(String queueId, long lastEventId, int longPollTimeoutSeconds) {}
