package main

import (
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

// ForecastProvider fetches a formatted weather forecast.
type ForecastProvider interface {
	Forecast(location, apiKey string) (string, error)
}

// OpenWeatherClient calls the OpenWeather forecast API.
type OpenWeatherClient struct {
	http *http.Client
}

func newOpenWeatherClient() *OpenWeatherClient {
	return &OpenWeatherClient{
		http: &http.Client{Timeout: 30 * time.Second},
	}
}

// compile-time interface check
var _ ForecastProvider = (*OpenWeatherClient)(nil)

func (c *OpenWeatherClient) Forecast(location, apiKey string) (string, error) {
	u := "https://api.openweathermap.org/data/2.5/forecast?q=" +
		url.QueryEscape(location) +
		"&appid=" + apiKey +
		"&units=metric&cnt=4"

	resp, err := c.http.Get(u)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return "", err
	}

	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("OpenWeather returned status %d: %s", resp.StatusCode, body)
	}

	return parseForecast(body)
}

type weatherResponse struct {
	City struct {
		Name string `json:"name"`
	} `json:"city"`
	List []forecastEntry `json:"list"`
}

type forecastEntry struct {
	DtTxt string `json:"dt_txt"`
	Main  *struct {
		Temp float64 `json:"temp"`
	} `json:"main"`
	Weather []struct {
		Description string `json:"description"`
	} `json:"weather"`
}

func parseForecast(data []byte) (string, error) {
	var wr weatherResponse
	if err := json.Unmarshal(data, &wr); err != nil {
		return "", fmt.Errorf("OpenWeather response is missing expected fields")
	}

	if wr.City.Name == "" {
		return "", fmt.Errorf("OpenWeather response is missing expected fields")
	}

	var valid []forecastEntry
	for _, e := range wr.List {
		if e.DtTxt != "" && e.Main != nil {
			valid = append(valid, e)
		}
	}

	if len(valid) == 0 {
		return "", fmt.Errorf("OpenWeather response is missing expected fields")
	}

	parts := make([]string, len(valid))
	for i, e := range valid {
		desc := "no description"
		if len(e.Weather) > 0 {
			desc = e.Weather[0].Description
		}
		parts[i] = fmt.Sprintf("%s %.1f C %s", e.DtTxt, e.Main.Temp, desc)
	}

	return fmt.Sprintf("Forecast for %s: %s", wr.City.Name, strings.Join(parts, "; ")), nil
}
