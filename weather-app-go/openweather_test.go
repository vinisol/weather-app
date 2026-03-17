package main

import (
	"testing"
)

func TestParseForecast_formats(t *testing.T) {
	data := []byte(`{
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
}`)

	got, err := parseForecast(data)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	want := "Forecast for Montreal: 2026-03-15 06:00:00 -3.9 C clear sky; 2026-03-15 09:00:00 -5.4 C few clouds"
	if got != want {
		t.Errorf("got:  %q\nwant: %q", got, want)
	}
}

func TestParseForecast_emptyList(t *testing.T) {
	data := []byte(`{
  "city": { "name": "Montreal" },
  "list": []
}`)

	_, err := parseForecast(data)
	if err == nil {
		t.Fatal("expected error for empty list, got nil")
	}

	want := "OpenWeather response is missing expected fields"
	if err.Error() != want {
		t.Errorf("got:  %q\nwant: %q", err.Error(), want)
	}
}

func TestParseForecast_skipsInvalidEntries(t *testing.T) {
	data := []byte(`{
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
}`)

	got, err := parseForecast(data)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}

	want := "Forecast for Montreal: 2026-03-15 06:00:00 -3.9 C clear sky"
	if got != want {
		t.Errorf("got:  %q\nwant: %q", got, want)
	}
}
