package com.weatherbot;

import java.util.List;

public record EventBatch(List<MessageEvent> events, long lastEventId) {}
