package com.weatherbot;

import java.io.IOException;

public interface StreamMessageSender {
    void sendStreamMessage(Config config, String content) throws IOException, InterruptedException;

    void sendStreamMessage(Config config, String stream, String topic, String content) throws IOException, InterruptedException;
}
