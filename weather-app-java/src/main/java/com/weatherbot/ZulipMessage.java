package com.weatherbot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ZulipMessage(
        long id,
        String type,
        String content,
        @JsonProperty("display_recipient") String displayRecipient,
        String subject,
        @JsonProperty("sender_email") String senderEmail
) {}
