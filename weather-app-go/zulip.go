package main

import (
	"context"
	"crypto/tls"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

// MessageSender posts formatted messages to a Zulip stream.
type MessageSender interface {
	// Send posts content to the stream and topic from config.
	Send(cfg *Config, content string) error
	// SendTo posts content to an explicit stream and topic.
	SendTo(cfg *Config, stream, topic, content string) error
}

// InteractiveClient extends MessageSender with event-queue methods
// needed by the interactive responder.
type InteractiveClient interface {
	MessageSender
	FetchBotEmail(cfg *Config) (string, error)
	RegisterMessageQueue(cfg *Config) (EventQueueRegistration, error)
	GetEvents(cfg *Config, queueID string, lastEventID int64, timeoutSecs int) (EventBatch, error)
}

// EventQueueRegistration holds data returned by /api/v1/register.
type EventQueueRegistration struct {
	QueueID         string
	LastEventID     int64
	LongPollTimeout int // seconds
}

// EventBatch holds events from a single /api/v1/events response.
type EventBatch struct {
	Events      []MessageEvent
	LastEventID int64
}

// MessageEvent is a single Zulip event.
type MessageEvent struct {
	ID      int64         `json:"id"`
	Type    string        `json:"type"`
	Message *ZulipMessage `json:"message"`
}

// ZulipMessage is the message payload inside a MessageEvent.
type ZulipMessage struct {
	ID               int64  `json:"id"`
	Type             string `json:"type"`
	Content          string `json:"content"`
	DisplayRecipient string `json:"display_recipient"`
	Subject          string `json:"subject"`
	SenderEmail      string `json:"sender_email"`
}

// ZulipClient calls the Zulip REST API with HTTP Basic auth.
// It stores the transport directly so each method can set its own timeout.
type ZulipClient struct {
	transport *http.Transport
}

func newZulipClient(allowInsecureTLS bool) *ZulipClient {
	transport := &http.Transport{}
	if allowInsecureTLS {
		transport.TLSClientConfig = &tls.Config{InsecureSkipVerify: true} //nolint:gosec
	}
	return &ZulipClient{transport: transport}
}

// compile-time interface check
var _ InteractiveClient = (*ZulipClient)(nil)

func (c *ZulipClient) Send(cfg *Config, content string) error {
	return c.SendTo(cfg, cfg.ZulipStream, cfg.ZulipTopic, content)
}

func (c *ZulipClient) SendTo(cfg *Config, stream, topic, content string) error {
	form := "type=stream" +
		"&to=" + url.QueryEscape(stream) +
		"&topic=" + url.QueryEscape(topic) +
		"&content=" + url.QueryEscape(content)
	return c.post(cfg, "/api/v1/messages", form)
}

func (c *ZulipClient) FetchBotEmail(cfg *Config) (string, error) {
	data, err := c.get(cfg, "/api/v1/users/me", 20)
	if err != nil {
		return "", err
	}
	var resp struct {
		Email string `json:"email"`
	}
	if err := json.Unmarshal(data, &resp); err != nil || resp.Email == "" {
		return "", fmt.Errorf("Zulip users/me response did not include email")
	}
	return resp.Email, nil
}

func (c *ZulipClient) RegisterMessageQueue(cfg *Config) (EventQueueRegistration, error) {
	form := "event_types=" + url.QueryEscape(`["message"]`) + "&all_public_streams=true"
	data, err := c.postBody(cfg, "/api/v1/register", form)
	if err != nil {
		return EventQueueRegistration{}, err
	}
	var resp struct {
		QueueID         string `json:"queue_id"`
		LastEventID     int64  `json:"last_event_id"`
		LongPollTimeout int    `json:"event_queue_longpoll_timeout_seconds"`
	}
	if err := json.Unmarshal(data, &resp); err != nil {
		return EventQueueRegistration{}, fmt.Errorf("Zulip register: unexpected response: %w", err)
	}
	return EventQueueRegistration{
		QueueID:         resp.QueueID,
		LastEventID:     resp.LastEventID,
		LongPollTimeout: resp.LongPollTimeout,
	}, nil
}

func (c *ZulipClient) GetEvents(cfg *Config, queueID string, lastEventID int64, timeoutSecs int) (EventBatch, error) {
	path := "/api/v1/events?queue_id=" + url.QueryEscape(queueID) +
		"&last_event_id=" + fmt.Sprintf("%d", lastEventID)
	// Add 10s buffer so the HTTP timeout doesn't fire before the long-poll returns.
	data, err := c.get(cfg, path, timeoutSecs+10)
	if err != nil {
		return EventBatch{}, err
	}
	var resp struct {
		Events []MessageEvent `json:"events"`
	}
	if err := json.Unmarshal(data, &resp); err != nil {
		return EventBatch{}, fmt.Errorf("Zulip events: unexpected response: %w", err)
	}
	newestID := lastEventID
	for _, e := range resp.Events {
		if e.ID > newestID {
			newestID = e.ID
		}
	}
	return EventBatch{Events: resp.Events, LastEventID: newestID}, nil
}

// post sends a form-encoded POST and discards the response body on success.
func (c *ZulipClient) post(cfg *Config, path, formBody string) error {
	_, err := c.postBody(cfg, path, formBody)
	return err
}

// postBody sends a form-encoded POST and returns the response body on success.
func (c *ZulipClient) postBody(cfg *Config, path, formBody string) ([]byte, error) {
	req, err := http.NewRequest(http.MethodPost, cfg.ZulipURL+path, strings.NewReader(formBody))
	if err != nil {
		return nil, err
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	req.Header.Set("Authorization", basicAuth(cfg.ZulipBotEmail, cfg.ZulipBotAPIKey))
	if cfg.ZulipHostHeader != "" {
		req.Host = cfg.ZulipHostHeader
	}
	return c.do(req, 30*time.Second)
}

// get sends an authenticated GET and returns the response body on success.
func (c *ZulipClient) get(cfg *Config, path string, timeoutSecs int) ([]byte, error) {
	req, err := http.NewRequest(http.MethodGet, cfg.ZulipURL+path, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Authorization", basicAuth(cfg.ZulipBotEmail, cfg.ZulipBotAPIKey))
	if cfg.ZulipHostHeader != "" {
		req.Host = cfg.ZulipHostHeader
	}
	return c.do(req, time.Duration(timeoutSecs)*time.Second)
}

func (c *ZulipClient) do(req *http.Request, timeout time.Duration) ([]byte, error) {
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()

	client := &http.Client{Transport: c.transport}
	resp, err := client.Do(req.WithContext(ctx))
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return nil, err
	}
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("Zulip returned status %d: %s", resp.StatusCode, body)
	}
	return body, nil
}

func basicAuth(email, apiKey string) string {
	return "Basic " + base64.StdEncoding.EncodeToString([]byte(email+":"+apiKey))
}
