package com.weatherbot;

import java.io.IOException;

public interface ForecastProvider {
    String fetchFormattedForecast(Config config) throws IOException, InterruptedException;

    String fetchFormattedForecast(String location, String apiKey) throws IOException, InterruptedException;
}
