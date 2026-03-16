package com.weatherbot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public final class OpenWeatherClient implements ForecastProvider {
    private static final ObjectMapper DEFAULT_OBJECT_MAPPER = new ObjectMapper();

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public OpenWeatherClient() {
        this(
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build(),
                DEFAULT_OBJECT_MAPPER
        );
    }

    OpenWeatherClient(HttpClient httpClient, ObjectMapper objectMapper) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public String fetchFormattedForecast(Config config) throws IOException, InterruptedException {
        return fetchFormattedForecast(config.weatherLocation(), config.openWeatherApiKey());
    }

    @Override
    public String fetchFormattedForecast(String location, String apiKey) throws IOException, InterruptedException {
        String encodedLocation = URLEncoder.encode(location, StandardCharsets.UTF_8);
        URI uri = URI.create("https://api.openweathermap.org/data/2.5/forecast?q="
                + encodedLocation
                + "&appid="
                + apiKey
                + "&units=metric&cnt=4");

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("OpenWeather returned status " + response.statusCode() + ": " + response.body());
        }

        return formatForecastResponse(response.body(), objectMapper);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record WeatherResponse(City city, ForecastEntry[] list) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record City(String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ForecastEntry(
            @JsonProperty("dt_txt") String dtTxt,
            Main main,
            Condition[] weather
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Main(double temp) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Condition(String description) {}

    static String formatForecastResponse(String json) throws IOException {
        return formatForecastResponse(json, DEFAULT_OBJECT_MAPPER);
    }

    private static String formatForecastResponse(String json, ObjectMapper objectMapper) throws IOException {
        WeatherResponse weather = objectMapper.readValue(json, WeatherResponse.class);
        validateWeatherResponse(weather);
        return formatForecast(weather);
    }

    private static void validateWeatherResponse(WeatherResponse weather) throws IOException {
        if (weather == null || weather.city() == null || weather.city().name() == null) {
            throw new IOException("OpenWeather response is missing expected fields");
        }
        boolean hasUsableEntry = weather.list() != null
                && Arrays.stream(weather.list()).anyMatch(OpenWeatherClient::hasRequiredEntryFields);
        if (!hasUsableEntry) {
            throw new IOException("OpenWeather response is missing expected fields");
        }
    }

    private static String formatForecast(WeatherResponse weather) {
        String entries = Arrays.stream(weather.list())
                .filter(OpenWeatherClient::hasRequiredEntryFields)
                .map(OpenWeatherClient::formatEntry)
                .collect(Collectors.joining("; "));

        return String.format(Locale.ROOT, "Forecast for %s: %s", weather.city().name(), entries);
    }

    private static boolean hasRequiredEntryFields(ForecastEntry entry) {
        return entry != null && entry.dtTxt() != null && entry.main() != null;
    }

    private static String formatEntry(ForecastEntry entry) {
        String description = entry.weather() != null && entry.weather().length > 0 ? entry.weather()[0].description() : "no description";
        return String.format(Locale.ROOT, "%s %.1f C %s", entry.dtTxt(), entry.main().temp(), description);
    }
}
