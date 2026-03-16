package com.weatherbot;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpenWeatherClientTest {
    @Test
    void formatsForecastResponse() throws IOException {
        String json = """
                {
                  "city": { "name": "Montreal" },
                  "list": [
                    {
                      "dt_txt": "2026-03-15 06:00:00",
                      "main": { "temp": -3.9 },
                      "weather": [ { "description": "clear sky" } ]
                    },
                    {
                      "dt_txt": "2026-03-15 09:00:00",
                      "main": { "temp": -5.4 },
                      "weather": [ { "description": "few clouds" } ]
                    }
                  ]
                }
                """;

        String formatted = OpenWeatherClient.formatForecastResponse(json);

        assertEquals(
                "Forecast for Montreal: 2026-03-15 06:00:00 -3.9 C clear sky; 2026-03-15 09:00:00 -5.4 C few clouds",
                formatted
        );
    }

    @Test
    void failsWhenForecastResponseIsMissingExpectedFields() {
        String json = """
                {
                  "city": { "name": "Montreal" },
                  "list": []
                }
                """;

        IOException exception = assertThrows(IOException.class, () -> OpenWeatherClient.formatForecastResponse(json));

        assertEquals("OpenWeather response is missing expected fields", exception.getMessage());
    }

    @Test
    void ignoresForecastEntriesMissingRequiredFieldsWhenOthersAreUsable() throws IOException {
        String json = """
                {
                  "city": { "name": "Montreal" },
                  "list": [
                    {
                      "dt_txt": "2026-03-15 06:00:00",
                      "main": { "temp": -3.9 },
                      "weather": [ { "description": "clear sky" } ]
                    },
                    {
                      "dt_txt": null,
                      "weather": [ { "description": "broken" } ]
                    }
                  ]
                }
                """;

        String formatted = OpenWeatherClient.formatForecastResponse(json);

        assertEquals("Forecast for Montreal: 2026-03-15 06:00:00 -3.9 C clear sky", formatted);
    }
}
