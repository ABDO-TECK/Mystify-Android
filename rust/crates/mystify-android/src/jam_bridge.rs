//! Hardened JNI bridge for native Spotify Jam (`social-connect/v2` + `v3` fallbacks).
//!
//! All entry points wrap execution inside `std::panic::catch_unwind` so Rust panics never
//! unwind across the FFI boundary. Shortlink resolution stays strictly on official Spotify
//! HTTPS hosts (`spotify.link`, `spotify.app.link`, `open.spotify.com`).

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jstring, JNI_TRUE};
use jni::JNIEnv;
use mystify_core::jam::{self, JamClient, JamSession};
use serde::Serialize;
use std::panic::{catch_unwind, AssertUnwindSafe};

#[derive(Debug, Clone, Serialize)]
struct JamMemberJson {
    id: String,
    username: String,
    display_name: String,
    avatar_url: Option<String>,
    is_host: bool,
    is_me: bool,
}

#[derive(Debug, Clone, Serialize)]
struct JamSessionJson {
    session_id: String,
    join_token: String,
    share_url: String,
    host_name: String,
    is_host: bool,
    queue_only_mode: bool,
    member_count: usize,
    members: Vec<JamMemberJson>,
}

const DEFAULT_LOCAL_DEVICE_ID: &str = "mystify-android";

impl JamSessionJson {
    fn from_session(s: &JamSession, share_url_override: Option<String>) -> Self {
        let host_member = s.host_member();
        let host_name = host_member
            .map(|m| m.effective_display_name().to_string())
            .unwrap_or_else(|| "Spotify host".to_string());
        let members: Vec<JamMemberJson> = s
            .session_members
            .iter()
            .map(|m| JamMemberJson {
                id: m.id.clone(),
                username: m.username.clone(),
                display_name: m.effective_display_name().to_string(),
                avatar_url: m.best_image_url().map(str::to_string),
                is_host: s.is_member_owner(m),
                is_me: m.is_current_user || (s.is_session_owner && s.is_member_owner(m)),
            })
            .collect();
        let count = members.len().max(s.session_members.len());
        let share_url = share_url_override
            .filter(|u| !u.trim().is_empty())
            .or_else(|| s.share_url())
            .unwrap_or_default();
        Self {
            session_id: s.session_id.clone(),
            join_token: s.join_token().unwrap_or_default(),
            share_url,
            host_name,
            is_host: s.is_session_owner,
            queue_only_mode: s.queue_only_mode,
            member_count: count,
            members,
        }
    }
}

impl From<&JamSession> for JamSessionJson {
    fn from(s: &JamSession) -> Self {
        Self::from_session(s, None)
    }
}

fn jni_guard(env: &JNIEnv, f: impl FnOnce() -> Result<String, String>) -> jstring {
    let out = match catch_unwind(AssertUnwindSafe(f)) {
        Ok(Ok(json)) => json,
        Ok(Err(msg)) => crate::json_err(msg),
        Err(_) => crate::json_err("native Jam engine caught unexpected panic"),
    };
    crate::to_jstring(env, &out)
}

fn read_str(env: &mut JNIEnv, input: &JString) -> Result<String, String> {
    env.get_string(input)
        .map(|s| s.into())
        .map_err(|e| format!("invalid JNI string: {e}"))
}

fn jam_client() -> Result<(JamClient, String), String> {
    let (api, username, _) = crate::auth_snapshot().ok_or_else(|| "Not signed in".to_string())?;
    Ok((JamClient::new(api), username))
}

fn local_device_id(username: &str) -> String {
    let trimmed = username.trim();
    if trimmed.is_empty() {
        DEFAULT_LOCAL_DEVICE_ID.to_string()
    } else {
        // Stable per-account Connect device identifier for Jam REST calls.
        let mut out = String::with_capacity(DEFAULT_LOCAL_DEVICE_ID.len() + 1 + trimmed.len().min(24));
        out.push_str(DEFAULT_LOCAL_DEVICE_ID);
        out.push('-');
        for ch in trimmed.chars().filter(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '_').take(24) {
            out.push(ch);
        }
        out
    }
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamResolveLink(
    mut env: JNIEnv,
    _class: JClass,
    raw_link: JString,
) -> jstring {
    let raw = read_str(&mut env, &raw_link);
    jni_guard(&env, || {
        let input = raw?;
        if let Some(link) = jam::parse_jam_link(&input, true) {
            let token = match link {
                jam::JamLink::Token(t) => t,
                jam::JamLink::ShortLink(_) => crate::runtime()
                    .block_on(jam::resolve_jam_token(&input))
                    .map_err(|e| e.to_string())?,
            };
            Ok(serde_json::json!({
                "ok": true,
                "token": token,
            })
            .to_string())
        } else {
            Err("Not a valid Spotify Jam link or token".into())
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamState(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    jni_guard(&env, || {
        let (client, username) = jam_client()?;
        let dev_id = local_device_id(&username);
        let session = crate::runtime()
            .block_on(client.current_session(Some(dev_id.as_str()), None))
            .map_err(|e| e.to_string())?;
        Ok(serde_json::json!({
            "ok": true,
            "active": session.is_some(),
            "session": session.as_ref().map(JamSessionJson::from),
        })
        .to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamStart(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    jni_guard(&env, || {
        let (client, username) = jam_client()?;
        let dev_id = local_device_id(&username);
        let (session, share_url) = crate::runtime().block_on(async {
            let mut session = client
                .start_session(&dev_id, None)
                .await
                .map_err(|e| e.to_string())?;
            let url = client.generate_invite_link(&session).await;
            if let Some(ref link) = url {
                if session.join_token().is_none() {
                    if let Some(jam::JamLink::Token(t)) = jam::parse_jam_link(link, false) {
                        session.join_session_token = Some(t);
                    }
                }
            }
            Ok::<(JamSession, Option<String>), String>((session, url))
        })?;
        let dto = JamSessionJson::from_session(&session, share_url);
        Ok(serde_json::json!({
            "ok": true,
            "session": dto,
        })
        .to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamJoin(
    mut env: JNIEnv,
    _class: JClass,
    link_or_token: JString,
    listen_on_host: jboolean,
) -> jstring {
    let raw = read_str(&mut env, &link_or_token);
    let remote = listen_on_host == JNI_TRUE;
    jni_guard(&env, || {
        let (client, username) = jam_client()?;
        let dev_id = local_device_id(&username);
        let input = raw?;
        let mode = if remote {
            jam::JamJoinMode::ControlOnly
        } else {
            jam::JamJoinMode::ListenAndControl
        };
        let outcome = crate::runtime().block_on(async {
            let token = jam::resolve_jam_token(&input)
                .await
                .map_err(|e| e.to_string())?;
            client
                .join_session(&token, &dev_id, mode, None)
                .await
                .map_err(|e| e.to_string())
        })?;
        Ok(serde_json::json!({
            "ok": true,
            "fell_back_to_control": outcome.fell_back_to_control,
            "session": JamSessionJson::from(&outcome.session),
        })
        .to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamLeave(
    mut env: JNIEnv,
    _class: JClass,
    session_id: JString,
    end_for_all: jboolean,
) -> jstring {
    let sid = read_str(&mut env, &session_id);
    let as_host = end_for_all == JNI_TRUE;
    jni_guard(&env, || {
        let (client, username) = jam_client()?;
        let dev_id = local_device_id(&username);
        let id = sid?;
        if id.trim().is_empty() {
            return Err("Empty Jam session id".into());
        }
        crate::runtime().block_on(async {
            if as_host {
                client
                    .end_session(&id, Some(dev_id.as_str()), None)
                    .await
                    .map_err(|e| e.to_string())
            } else {
                client
                    .leave_session(&id, Some(dev_id.as_str()), None)
                    .await
                    .map_err(|e| e.to_string())
            }
        })?;
        Ok(serde_json::json!({ "ok": true }).to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamSetQueueOnly(
    env: JNIEnv,
    _class: JClass,
    _session_id: JString,
    queue_only: jboolean,
) -> jstring {
    let qo = queue_only == JNI_TRUE;
    jni_guard(&env, || {
        let (client, _username) = jam_client()?;
        crate::runtime()
            .block_on(client.set_queue_only_mode(qo, None))
            .map_err(|e| e.to_string())?;
        Ok(serde_json::json!({ "ok": true, "queue_only_mode": qo }).to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeJamKick(
    mut env: JNIEnv,
    _class: JClass,
    session_id: JString,
    member_id: JString,
) -> jstring {
    let sid = read_str(&mut env, &session_id);
    let mid = read_str(&mut env, &member_id);
    jni_guard(&env, || {
        let (client, username) = jam_client()?;
        let dev_id = local_device_id(&username);
        let id = sid?;
        let target = mid?;
        crate::runtime()
            .block_on(client.kick_member(&id, &target, Some(dev_id.as_str()), None))
            .map_err(|e| e.to_string())?;
        Ok(serde_json::json!({ "ok": true }).to_string())
    })
}
