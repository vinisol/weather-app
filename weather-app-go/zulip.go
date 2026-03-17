package main

import (
	"crypto/tls"
	"encoding/base64"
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

// ZulipClient calls the Zulip REST API with HTTP Basic auth.
type ZulipClient struct {
	http *http.Client
}

func newZulipClient(allowInsecureTLS bool) *ZulipClient {
	transport := &http.Transport{}
	if allowInsecureTLS {
		transport.TLSClientConfig = &tls.Config{InsecureSkipVerify: true} //nolint:gosec
	}
	return &ZulipClient{
		http: &http.Client{
			Transport: transport,
			Timeout:   30 * time.Second,
		},
	}
}

// compile-time interface check
var _ MessageSender = (*ZulipClient)(nil)

func (c *ZulipClient) Send(cfg *Config, content string) error {
	return c.SendTo(cfg, cfg.ZulipStream, cfg.ZulipTopic, content)
}

func (c *ZulipClient) SendTo(cfg *Config, stream, topic, content string) error {
	body := "type=stream" +
		"&to=" + url.QueryEscape(stream) +
		"&topic=" + url.QueryEscape(topic) +
		"&content=" + url.QueryEscape(content)
	return c.post(cfg, "/api/v1/messages", body)
}

func (c *ZulipClient) post(cfg *Config, path, formBody string) error {
	req, err := http.NewRequest(http.MethodPost, cfg.ZulipURL+path, strings.NewReader(formBody))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	req.Header.Set("Authorization", basicAuth(cfg.ZulipBotEmail, cfg.ZulipBotAPIKey))
	if cfg.ZulipHostHeader != "" {
		req.Host = cfg.ZulipHostHeader
	}

	resp, err := c.http.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		body, _ := io.ReadAll(resp.Body)
		return fmt.Errorf("Zulip returned status %d: %s", resp.StatusCode, body)
	}
	return nil
}

func basicAuth(email, apiKey string) string {
	return "Basic " + base64.StdEncoding.EncodeToString([]byte(email+":"+apiKey))
}
