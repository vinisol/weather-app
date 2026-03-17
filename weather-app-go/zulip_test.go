package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestFetchBotEmail(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodGet || r.URL.Path != "/api/v1/users/me" {
			t.Errorf("unexpected request: %s %s", r.Method, r.URL.Path)
		}
		json.NewEncoder(w).Encode(map[string]string{"email": "bot@example.com"}) //nolint:errcheck
	}))
	defer srv.Close()

	cfg := testConfig()
	cfg.ZulipURL = srv.URL

	email, err := newZulipClient(false).FetchBotEmail(cfg)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if email != "bot@example.com" {
		t.Errorf("got %q, want %q", email, "bot@example.com")
	}
}

func TestFetchBotEmail_missingEmailField(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		json.NewEncoder(w).Encode(map[string]string{"name": "bot"}) //nolint:errcheck
	}))
	defer srv.Close()

	cfg := testConfig()
	cfg.ZulipURL = srv.URL

	_, err := newZulipClient(false).FetchBotEmail(cfg)
	if err == nil {
		t.Fatal("expected error for missing email field, got nil")
	}
}

func TestRegisterMessageQueue(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost || r.URL.Path != "/api/v1/register" {
			t.Errorf("unexpected request: %s %s", r.Method, r.URL.Path)
		}
		json.NewEncoder(w).Encode(map[string]interface{}{ //nolint:errcheck
			"queue_id":      "1:2",
			"last_event_id": 42,
			"event_queue_longpoll_timeout_seconds": 90,
		})
	}))
	defer srv.Close()

	cfg := testConfig()
	cfg.ZulipURL = srv.URL

	reg, err := newZulipClient(false).RegisterMessageQueue(cfg)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if reg.QueueID != "1:2" {
		t.Errorf("queueID: got %q, want %q", reg.QueueID, "1:2")
	}
	if reg.LastEventID != 42 {
		t.Errorf("lastEventID: got %d, want 42", reg.LastEventID)
	}
	if reg.LongPollTimeout != 90 {
		t.Errorf("longPollTimeout: got %d, want 90", reg.LongPollTimeout)
	}
}

func TestGetEvents_returnsEventsAndTracksLastID(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodGet || r.URL.Path != "/api/v1/events" {
			t.Errorf("unexpected request: %s %s", r.Method, r.URL.Path)
		}
		if r.URL.Query().Get("queue_id") != "1:2" {
			t.Errorf("queue_id: got %q, want %q", r.URL.Query().Get("queue_id"), "1:2")
		}
		if r.URL.Query().Get("last_event_id") != "5" {
			t.Errorf("last_event_id: got %q, want %q", r.URL.Query().Get("last_event_id"), "5")
		}
		json.NewEncoder(w).Encode(map[string]interface{}{ //nolint:errcheck
			"events": []map[string]interface{}{
				{
					"id":   10,
					"type": "message",
					"message": map[string]interface{}{
						"id": 1, "type": "stream", "content": "Toronto",
						"display_recipient": "weather", "subject": "forecast",
						"sender_email": "user@example.com",
					},
				},
				{"id": 15, "type": "heartbeat"},
			},
		})
	}))
	defer srv.Close()

	cfg := testConfig()
	cfg.ZulipURL = srv.URL

	batch, err := newZulipClient(false).GetEvents(cfg, "1:2", 5, 20)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if len(batch.Events) != 2 {
		t.Fatalf("events: got %d, want 2", len(batch.Events))
	}
	if batch.LastEventID != 15 {
		t.Errorf("lastEventID: got %d, want 15", batch.LastEventID)
	}
	msg := batch.Events[0].Message
	if msg == nil {
		t.Fatal("expected message on first event, got nil")
	}
	if msg.Content != "Toronto" {
		t.Errorf("content: got %q, want %q", msg.Content, "Toronto")
	}
	if msg.SenderEmail != "user@example.com" {
		t.Errorf("senderEmail: got %q, want %q", msg.SenderEmail, "user@example.com")
	}
}

func TestGetEvents_nonOKStatusIsError(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusBadRequest)
		w.Write([]byte(`{"msg":"Bad event queue ID"}`)) //nolint:errcheck
	}))
	defer srv.Close()

	cfg := testConfig()
	cfg.ZulipURL = srv.URL

	_, err := newZulipClient(false).GetEvents(cfg, "expired", 0, 20)
	if err == nil {
		t.Fatal("expected error for non-200 response, got nil")
	}
}
