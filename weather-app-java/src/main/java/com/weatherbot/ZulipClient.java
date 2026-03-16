package com.weatherbot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

public final class ZulipClient implements InteractiveMessageClient {
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 20_000;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void sendStreamMessage(Config config, String content) throws IOException, InterruptedException {
        sendStreamMessage(config, config.zulipStream(), config.zulipTopic(), content);
    }

    @Override
    public void sendStreamMessage(Config config, String stream, String topic, String content) throws IOException, InterruptedException {
        String form = "type=stream"
                + "&to=" + encode(stream)
                + "&topic=" + encode(topic)
                + "&content=" + encode(content);

        HttpURLConnection connection = openAuthenticatedConnection(config, "/api/v1/messages", "POST", DEFAULT_READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");

        try (OutputStream outputStream = connection.getOutputStream()) {
            outputStream.write(form.getBytes(StandardCharsets.UTF_8));
        }

        int statusCode = connection.getResponseCode();
        if (statusCode != 200) {
            String responseBody = readResponseBody(connection);
            throw new IOException("Zulip returned status " + statusCode + ": " + responseBody);
        }
    }

    @Override
    public EventQueueRegistration registerMessageQueue(Config config) throws IOException {
        String form = "event_types=" + encode("[\"message\"]")
                + "&all_public_streams=true";

        HttpURLConnection connection = openAuthenticatedConnection(config, "/api/v1/register", "POST", DEFAULT_READ_TIMEOUT_MS);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");

        try (OutputStream outputStream = connection.getOutputStream()) {
            outputStream.write(form.getBytes(StandardCharsets.UTF_8));
        }

        int statusCode = connection.getResponseCode();
        String responseBody = readResponseBody(connection);
        if (statusCode != 200) {
            throw new IOException("Zulip register returned status " + statusCode + ": " + responseBody);
        }

        RegisterResponse response = objectMapper.readValue(responseBody, RegisterResponse.class);
        return new EventQueueRegistration(response.queueId(), response.lastEventId(), response.longPollTimeoutSeconds());
    }

    @Override
    public EventBatch getEvents(Config config, String queueId, long lastEventId, int readTimeoutSeconds) throws IOException {
        String path = "/api/v1/events?queue_id=" + encode(queueId) + "&last_event_id=" + lastEventId;
        HttpURLConnection connection = openAuthenticatedConnection(config, path, "GET", readTimeoutSeconds * 1_000);

        int statusCode = connection.getResponseCode();
        String responseBody = readResponseBody(connection);
        if (statusCode != 200) {
            throw new IOException("Zulip events returned status " + statusCode + ": " + responseBody);
        }

        EventsResponse response = objectMapper.readValue(responseBody, EventsResponse.class);
        List<MessageEvent> events = response.events() == null ? List.of() : response.events();
        long newestEventId = events.stream()
                .mapToLong(MessageEvent::id)
                .max()
                .orElse(lastEventId);
        return new EventBatch(events, newestEventId);
    }

    @Override
    public String fetchOwnSenderEmail(Config config) throws IOException {
        HttpURLConnection connection = openAuthenticatedConnection(config, "/api/v1/users/me", "GET", DEFAULT_READ_TIMEOUT_MS);

        int statusCode = connection.getResponseCode();
        String responseBody = readResponseBody(connection);
        if (statusCode != 200) {
            throw new IOException("Zulip users/me returned status " + statusCode + ": " + responseBody);
        }

        UserMeResponse response = objectMapper.readValue(responseBody, UserMeResponse.class);
        if (response.email() == null || response.email().isBlank()) {
            throw new IOException("Zulip users/me response did not include email: " + responseBody);
        }
        return response.email();
    }

    private HttpURLConnection openAuthenticatedConnection(Config config, String path, String method, int readTimeoutMs) throws IOException {
        HttpURLConnection connection = openConnection(config, path);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(readTimeoutMs);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestMethod(method);
        connection.setRequestProperty("Authorization", basicAuth(config.zulipBotEmail(), config.zulipBotApiKey()));
        if (!config.zulipHostHeader().isBlank()) {
            connection.setRequestProperty("Host", config.zulipHostHeader());
        }
        return connection;
    }

    private static String basicAuth(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static HttpURLConnection openConnection(Config config, String path) throws IOException {
        URL url = URI.create(config.zulipUrl() + path).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        if (!config.zulipAllowInsecureTls() || !(connection instanceof HttpsURLConnection httpsConnection)) {
            return connection;
        }

        try {
            TrustManager[] trustAllManagers = new TrustManager[]{
                    new X509TrustManager() {
                        @Override
                        public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                            return new java.security.cert.X509Certificate[0];
                        }

                        @Override
                        public void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) {}

                        @Override
                        public void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) {}
                    }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAllManagers, new SecureRandom());
            HostnameVerifier trustAllHostnames = (hostname, session) -> true;

            httpsConnection.setSSLSocketFactory(sslContext.getSocketFactory());
            httpsConnection.setHostnameVerifier(trustAllHostnames);
            return httpsConnection;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to create insecure TLS client", exception);
        }
    }

    private static String readResponseBody(HttpURLConnection connection) throws IOException {
        InputStream stream = connection.getErrorStream() != null ? connection.getErrorStream() : connection.getInputStream();
        if (stream == null) {
            return "";
        }

        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RegisterResponse(
            @JsonProperty("queue_id") String queueId,
            @JsonProperty("last_event_id") long lastEventId,
            @JsonProperty("event_queue_longpoll_timeout_seconds") int longPollTimeoutSeconds
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EventsResponse(List<MessageEvent> events) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserMeResponse(String email) {}
}
