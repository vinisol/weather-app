package com.weatherbot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MessageEvent(long id, String type, ZulipMessage message) {}
