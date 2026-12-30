use crate::auth::AuthSession;
use crate::error::SpotifyError;
use reqwest::header::{ACCEPT, AUTHORIZATION, CONTENT_TYPE, RANGE, USER_AGENT};
use reqwest::Method;
use serde_json::Value;
use mystify_proto::USER_AGENT as SPOTIFY_UA;

pub const SPOTIFY_DESKTOP_VERSION: &str = mystify_proto::DESKTOP_VERSION;
pub const SPOTIFY_USER_AGENT: &str = SPOTIFY_UA;

static ACCEPT_LANGUAGE: std::sync::Mutex<Option<String>> = std::sync::Mutex::new(None);

/// Sets the `Accept-Language` sent to Spotify, so its labels come back in the UI's language.
pub fn set_accept_language(value: Option<String>) {
    if let Ok(mut slot) = ACCEPT_LANGUAGE.lock() {
        *slot = value;
    }
}

fn accept_language() -> Option<String> {
    ACCEPT_LANGUAGE.lock().ok().and_then(|v| v.clone())
}

/// The primary language tag ("id" from "id-ID,id;q=0.9").
pub fn language_code() -> Option<String> {
    let full = accept_language()?;
    let first = full.split(',').next()?.split(';').next()?.to_string();
    Some(first.split('-').next().unwrap_or(&first).to_string())
}

/// Thin authenticated HTTP client for Spotify spclient / api-partner.
///
/// Can be built either from a static token (`ApiClient::new`) or from a shared
/// auto-refreshing [`AuthSession`] (`ApiClient::from_session`). With a session,
/// requests refresh near expiry and transparently retry once on HTTP 401.
#[derive(Clone)]
pub struct ApiClient {
    http: reqwest::Client,
    token: String,
    session: Option<AuthSession>,
}

impl ApiClient {
    pub fn new(token: &str) -> Self {
        Self {
            http: build_http(),
            token: token.to_string(),
            session: None,
        }
    }

    pub fn from_session(session: &AuthSession) -> Self {
        Self {
            http: build_http(),
            token: String::new(),
            session: Some(session.clone()),
        }
    }

    async fn bearer(&self) -> Result<String, SpotifyError> {
        if let Some(session) = &self.session {
            return session.token().await;
        }
        if self.token.is_empty() {
            return Err(SpotifyError::MissingToken);
        }
        Ok(self.token.clone())
    }

    async fn send_auth<F>(&self, build: F) -> Result<reqwest::Response, SpotifyError>
    where
        F: Fn(&str) -> reqwest::RequestBuilder,
    {
        let token = self.bearer().await?;
        let resp = build(&token).send().await?;
        let status = resp.status().as_u16();
        if status == 401 {
            if let Some(session) = &self.session {
                if let Ok(new_token) = session.refresh_after_unauthorized(&token).await {
                    if new_token != token {
                        return Ok(build(&new_token).send().await?);
                    }
                }
            }
        } else if status == 429 && !resp.url().path().contains("/playplay/") {
            let wait = parse_retry_after(&resp).unwrap_or(std::time::Duration::from_secs(2));
            if wait <= std::time::Duration::from_secs(15) {
                tokio::time::sleep(wait).await;
                return Ok(build(&token).send().await?);
            }
        }
        Ok(resp)
    }

    /// Forces a fresh access token from the backing session. Used when a
    /// PlayPlay license call returns 403 for every format, which can happen
    /// when an access token was invalidated by another Spotify process.
    pub async fn force_refresh(&self) -> bool {
        match &self.session {
            Some(session) => session.refresh().await.is_ok(),
            None => false,
        }
    }

    pub async fn get_json(&self, url: &str) -> Result<Value, SpotifyError> {
        let resp = self
            .send_auth(|token| {
                let mut req = self.http
                    .get(url)
                    .header(AUTHORIZATION, format!("Bearer {token}"))
                    .header(ACCEPT, "application/json")
                    .header(USER_AGENT, SPOTIFY_UA)
                    .header("App-Platform", "Win32")
                    .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
                if let Some(lang) = accept_language() {
                    req = req.header(reqwest::header::ACCEPT_LANGUAGE, lang);
                }
                req
            })
            .await?;
        decode_json(resp).await
    }

    pub async fn get_bytes(&self, url: &str, accept: &str) -> Result<Vec<u8>, SpotifyError> {
        self.get_with_headers(url, &[("Accept", accept)]).await
    }

    pub async fn get_with_headers(&self, url: &str, headers: &[(&str, &str)]) -> Result<Vec<u8>, SpotifyError> {
        let resp = self
            .send_auth(|token| {
                let mut req = self.http
                    .get(url)
                    .header(AUTHORIZATION, format!("Bearer {token}"))
                    .header(USER_AGENT, SPOTIFY_UA)
                    .header("App-Platform", "Win32")
                    .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
                for (key, value) in headers {
                    req = req.header(*key, *value);
                }
                req
            })
            .await?;
        decode_bytes(resp).await
    }

    pub async fn post_json(&self, url: &str, body: &Value) -> Result<Value, SpotifyError> {
        let resp = self
            .send_auth(|token| {
                let mut req = self.http
                    .request(Method::POST, url)
                    .header(AUTHORIZATION, format!("Bearer {token}"))
                    .header(ACCEPT, "application/json")
                    .header(CONTENT_TYPE, "application/json")
                    .header(USER_AGENT, SPOTIFY_UA)
                    .header("App-Platform", "Win32")
                    .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
                if let Some(lang) = accept_language() {
                    req = req.header(reqwest::header::ACCEPT_LANGUAGE, lang);
                }
                req.json(body)
            })
            .await?;
        decode_json(resp).await
    }

    /// Authenticated PUT with optional JSON body for Spotify Connect transfer & controls.
    pub async fn put_json_empty(&self, url: &str, body: Option<&Value>) -> Result<(), SpotifyError> {
        self.send_auth(|token| {
            let mut req = self
                .http
                .request(Method::PUT, url)
                .header(AUTHORIZATION, format!("Bearer {token}"))
                .header(ACCEPT, "application/json")
                .header(USER_AGENT, SPOTIFY_UA)
                .header("App-Platform", "Win32")
                .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
            if let Some(lang) = accept_language() {
                req = req.header(reqwest::header::ACCEPT_LANGUAGE, lang);
            }
            if let Some(json) = body {
                req = req.header(CONTENT_TYPE, "application/json").json(json);
            }
            req
        })
        .await?;
        Ok(())
    }

    /// Authenticated HTTP request returning `(status, raw_bytes)` without forcing
    /// `App-Platform: WebPlayer`. Used by `social-connect` (Spotify Jam).
    pub async fn request_raw(
        &self,
        method: Method,
        url: &str,
        headers: &[(&str, &str)],
        body: Option<Vec<u8>>,
    ) -> Result<(u16, Vec<u8>), SpotifyError> {
        let body = body.map(std::sync::Arc::new);
        let resp = self
            .send_auth(|token| {
                let mut req = self
                    .http
                    .request(method.clone(), url)
                    .header(AUTHORIZATION, format!("Bearer {token}"))
                    .header(ACCEPT, "application/json")
                    .header(USER_AGENT, SPOTIFY_UA)
                    .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
                for (k, v) in headers {
                    req = req.header(*k, *v);
                }
                match &body {
                    Some(b) => {
                        req = req
                            .header(CONTENT_TYPE, "application/json")
                            .header(reqwest::header::CONTENT_LENGTH, b.len());
                        req.body((**b).clone())
                    }
                    None => {
                        if matches!(method, Method::POST | Method::PUT | Method::DELETE) {
                            req = req.header(reqwest::header::CONTENT_LENGTH, 0);
                        }
                        req
                    }
                }
            })
            .await?;
        let status = resp.status().as_u16();
        let bytes = resp.bytes().await?.to_vec();
        Ok((status, bytes))
    }

    /// Opens a minimal TLS HTTP/1.1 WebSocket handshake against `dealer.g2.spotify.com:443`
    /// solely to read the server-assigned `Spotify-Connection-Id` from the initial hello frame.
    /// Closes immediately afterward and never leaks tokens in errors.
    pub async fn dealer_connection_id(&self) -> Result<String, SpotifyError> {
        use base64::{engine::general_purpose::STANDARD, Engine};
        use ring::rand::{SecureRandom, SystemRandom};
        use tokio::io::{AsyncReadExt, AsyncWriteExt};

        let token = self.bearer().await?;
        let mut nonce = [0u8; 16];
        SystemRandom::new()
            .fill(&mut nonce)
            .map_err(|_| SpotifyError::Status {
                status: 0,
                body: "RNG unavailable".into(),
            })?;
        let ws_key = STANDARD.encode(nonce);

        let ws_http = crate::proxy::client_builder()
            .http1_only()
            .timeout(std::time::Duration::from_secs(6))
            .redirect(reqwest::redirect::Policy::none())
            .build()?;

        let mut url = reqwest::Url::parse("https://dealer.g2.spotify.com/")
            .map_err(|e| SpotifyError::Status {
                status: 0,
                body: e.to_string(),
            })?;
        url.query_pairs_mut().append_pair("access_token", &token);

        let resp = ws_http
            .get(url)
            .header("Connection", "Upgrade")
            .header("Upgrade", "websocket")
            .header("Sec-WebSocket-Version", "13")
            .header("Sec-WebSocket-Key", &ws_key)
            .send()
            .await?;

        if resp.status().as_u16() != 101 {
            return Err(SpotifyError::Status {
                status: resp.status().as_u16(),
                body: "Dealer handshake refused".into(),
            });
        }

        let mut upgraded = resp.upgrade().await?;
        // Read first server text frame (RFC 6455 unmasked).
        let mut hdr = [0u8; 2];
        tokio::time::timeout(std::time::Duration::from_secs(4), upgraded.read_exact(&mut hdr))
            .await
            .map_err(|_| SpotifyError::Status {
                status: 0,
                body: "Dealer hello timed out".into(),
            })??;

        let len_code = hdr[1] & 0x7f;
        let payload_len = match len_code {
            0..=125 => len_code as usize,
            126 => {
                let mut ext = [0u8; 2];
                tokio::time::timeout(std::time::Duration::from_secs(3), upgraded.read_exact(&mut ext))
                    .await
                    .map_err(|_| SpotifyError::Status {
                        status: 0,
                        body: "Dealer frame timeout".into(),
                    })??;
                u16::from_be_bytes(ext) as usize
            }
            _ => 0,
        };
        if payload_len == 0 || payload_len > 64 * 1024 {
            let _ = upgraded.shutdown().await;
            return Err(SpotifyError::Status {
                status: 0,
                body: "Unexpected dealer frame size".into(),
            });
        }
        let mut buf = vec![0u8; payload_len];
        tokio::time::timeout(std::time::Duration::from_secs(4), upgraded.read_exact(&mut buf))
            .await
            .map_err(|_| SpotifyError::Status {
                status: 0,
                body: "Dealer payload timeout".into(),
            })??;
        let _ = upgraded.shutdown().await;

        let hello: Value = serde_json::from_slice(&buf)?;
        let conn_id = hello
            .get("headers")
            .and_then(|h| h.get("Spotify-Connection-Id").or_else(|| h.get("spotify-connection-id")))
            .and_then(Value::as_str)
            .map(str::trim)
            .filter(|s| !s.is_empty())
            .map(str::to_string)
            .ok_or_else(|| SpotifyError::Status {
                status: 0,
                body: "Missing Spotify-Connection-Id".into(),
            })?;
        Ok(conn_id)
    }

    /// Authenticated POST returning unit (e.g., Connect `next`/`previous` commands).
    pub async fn post_empty(&self, url: &str) -> Result<(), SpotifyError> {
        self.send_auth(|token| {
            let mut req = self
                .http
                .request(Method::POST, url)
                .header(AUTHORIZATION, format!("Bearer {token}"))
                .header(ACCEPT, "application/json")
                .header(USER_AGENT, SPOTIFY_UA)
                .header("App-Platform", "Win32")
                .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION);
            if let Some(lang) = accept_language() {
                req = req.header(reqwest::header::ACCEPT_LANGUAGE, lang);
            }
            req
        })
        .await?;
        Ok(())
    }

    /// Authenticated POST with raw bytes and caller-provided headers. A
    /// `User-Agent` in `headers` overrides the default desktop UA.
    pub async fn post_bytes_with_headers(
        &self,
        url: &str,
        body: Vec<u8>,
        headers: &[(&str, &str)],
    ) -> Result<Vec<u8>, SpotifyError> {
        let has_ua = headers
            .iter()
            .any(|(k, _)| k.eq_ignore_ascii_case("user-agent"));
        let body = std::sync::Arc::new(body);
        let resp = self
            .send_auth(|token| {
                let mut req = self
                    .http
                    .request(Method::POST, url)
                    .header(AUTHORIZATION, format!("Bearer {token}"));
                for (k, v) in headers {
                    req = req.header(*k, *v);
                }
                if !has_ua {
                    req = req.header(USER_AGENT, SPOTIFY_UA);
                }
                req.body((*body).clone())
            })
            .await?;
        decode_bytes(resp).await
    }

    /// Unauthenticated GET with caller-provided headers (e.g. CDN audio).
    pub async fn get_public_bytes(
        &self,
        url: &str,
        headers: &[(&str, &str)],
    ) -> Result<Vec<u8>, SpotifyError> {
        let has_ua = headers
            .iter()
            .any(|(k, _)| k.eq_ignore_ascii_case("user-agent"));
        let mut req = self.http.request(Method::GET, url);
        for (k, v) in headers {
            req = req.header(*k, *v);
        }
        if !has_ua {
            req = req.header(USER_AGENT, SPOTIFY_UA);
        }
        let resp = req.send().await?;
        decode_bytes(resp).await
    }

    /// Unauthenticated GET enforcing a hard upper byte limit before buffering.
    pub async fn get_public_bytes_limited(
        &self,
        url: &str,
        headers: &[(&str, &str)],
        max_bytes: usize,
    ) -> Result<Vec<u8>, SpotifyError> {
        let has_ua = headers
            .iter()
            .any(|(k, _)| k.eq_ignore_ascii_case("user-agent"));
        let mut req = self.http.request(Method::GET, url);
        for (k, v) in headers {
            req = req.header(*k, *v);
        }
        if !has_ua {
            req = req.header(USER_AGENT, SPOTIFY_UA);
        }
        let mut resp = req.send().await?;
        let status = resp.status().as_u16();
        if !(200..300).contains(&status) {
            return Err(SpotifyError::Status {
                status,
                body: format!("HTTP {status}"),
            });
        }
        if resp.content_length().is_some_and(|n| n > max_bytes as u64) {
            return Err(SpotifyError::Io(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                "response exceeded size limit",
            )));
        }
        let mut out = Vec::new();
        while let Some(chunk) = resp.chunk().await? {
            if out.len().saturating_add(chunk.len()) > max_bytes {
                return Err(SpotifyError::Io(std::io::Error::new(
                    std::io::ErrorKind::InvalidData,
                    "response exceeded size limit",
                )));
            }
            out.extend_from_slice(&chunk);
        }
        Ok(out)
    }

    /// Unauthenticated GET that hands over the body as it arrives. `offset`
    /// asks for the rest of a file after an interrupted download.
    pub async fn open_public(
        &self,
        url: &str,
        offset: u64,
    ) -> Result<reqwest::Response, SpotifyError> {
        let resp = self
            .http
            .request(Method::GET, url)
            .header(RANGE, format!("bytes={offset}-"))
            .send()
            .await?;
        let status = resp.status().as_u16();
        if !resp.status().is_success() {
            let body = resp.text().await.unwrap_or_default();
            return Err(SpotifyError::Status { status, body });
        }
        if offset > 0 && status != 206 {
            return Err(SpotifyError::Status {
                status,
                body: "server ignored the range request".into(),
            });
        }
        Ok(resp)
    }

    /// Lightweight reachability check against Spotify using the configured HTTP client/proxy.
    /// Any HTTP response proves connectivity; only transport, DNS, or timeout errors return false.
    pub async fn probe_connectivity(&self) -> bool {
        const PROBE_URL: &str = "https://apresolve.spotify.com/";
        self.http
            .request(Method::HEAD, PROBE_URL)
            .timeout(std::time::Duration::from_secs(4))
            .send()
            .await
            .is_ok()
    }
}

fn parse_retry_after(resp: &reqwest::Response) -> Option<std::time::Duration> {
    parse_retry_after_header(resp.headers().get(reqwest::header::RETRY_AFTER)?.to_str().ok()?)
}

pub(crate) fn parse_retry_after_header(raw: &str) -> Option<std::time::Duration> {
    let secs = raw.trim().parse::<u64>().ok()?;
    Some(std::time::Duration::from_secs(secs.clamp(1, 120)))
}

fn build_http() -> reqwest::Client {
    crate::proxy::client_builder()
        .user_agent(SPOTIFY_UA)
        .build()
        .expect("build reqwest client")
}

async fn decode_json(resp: reqwest::Response) -> Result<Value, SpotifyError> {
    let bytes = decode_bytes(resp).await?;
    Ok(serde_json::from_slice(&bytes)?)
}

async fn decode_bytes(resp: reqwest::Response) -> Result<Vec<u8>, SpotifyError> {
    let status = resp.status().as_u16();
    // Never include a server's error page, URL, or user data in a 5xx report.
    if (500..600).contains(&status) {
        let path = resp.url().path();
        let service = if path.contains("storage-resolve") {
            "storage-resolve"
        } else if path.contains("metadata") || path.contains("extended") {
            "metadata"
        } else if path.contains("clienttoken") {
            "clienttoken"
        } else if path.contains("playplay") {
            "audio authorization"
        } else {
            "Spotify API"
        };
        return Err(SpotifyError::Status { status, body: service.into() });
    }
    let bytes = resp.bytes().await?;
    if !(200..300).contains(&status) {
        let body = String::from_utf8_lossy(&bytes).to_string();
        return Err(SpotifyError::Status { status, body });
    }
    Ok(bytes.to_vec())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::{Read, Write};

    #[tokio::test]
    async fn spotify_is_asked_for_the_language_of_the_app() {
        let listener = std::net::TcpListener::bind("127.0.0.1:0").unwrap();
        let url = format!("http://{}/", listener.local_addr().unwrap());
        let server = std::thread::spawn(move || {
            let (mut s, _) = listener.accept().unwrap();
            let mut buf = [0; 4096];
            let n = s.read(&mut buf).unwrap();
            s.write_all(b"HTTP/1.1 200 OK\r\ncontent-length: 2\r\nconnection: close\r\n\r\n{}").unwrap();
            String::from_utf8_lossy(&buf[..n]).to_lowercase()
        });
        set_accept_language(Some("fr-FR,fr;q=0.9".into()));
        ApiClient::new("t").get_json(&url).await.unwrap();
        set_accept_language(None);
        assert!(server.join().unwrap().contains("accept-language: fr-fr,fr;q=0.9\r\n"));
    }

    #[test]
    fn parses_retry_after_seconds_with_bounds() {
        assert_eq!(parse_retry_after_header("0"), Some(std::time::Duration::from_secs(1)));
        assert_eq!(parse_retry_after_header("5"), Some(std::time::Duration::from_secs(5)));
        assert_eq!(parse_retry_after_header(" 12 "), Some(std::time::Duration::from_secs(12)));
        assert_eq!(parse_retry_after_header("999"), Some(std::time::Duration::from_secs(120)));
        assert_eq!(parse_retry_after_header("invalid"), None);
    }
}
