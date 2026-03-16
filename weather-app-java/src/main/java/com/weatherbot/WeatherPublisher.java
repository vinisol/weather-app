package com.weatherbot;

import java.io.IOException;

public final class WeatherPublisher {
    private final ForecastProvider forecastProvider;
    private final StreamMessageSender messageSender;

    public WeatherPublisher(ForecastProvider forecastProvider, StreamMessageSender messageSender) {
        this.forecastProvider = forecastProvider;
        this.messageSender = messageSender;
    }

    public void publishOnce(Config config) throws IOException, InterruptedException {
        String message = forecastProvider.fetchFormattedForecast(config);
        messageSender.sendStreamMessage(config, message);
    }

    public void publishForecastForLocation(Config config, String location, String topic) throws IOException, InterruptedException {
        String message = forecastProvider.fetchFormattedForecast(location, config.openWeatherApiKey());
        messageSender.sendStreamMessage(config, config.zulipStream(), topic, message);
    }
}
