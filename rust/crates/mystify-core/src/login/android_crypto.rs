//! AES-256-GCM encryption for private Android files (`session.json`, `proxy.json`).
//!
//! The 32-byte master key is generated inside Android Keystore-wrapped storage and
//! supplied once during `MystifyNative.init(...)`. Files are written with a 5-byte
//! magic header (`MYST1`), a random 12-byte nonce, and the GCM ciphertext + tag.

use crate::error::SpotifyError;
use ring::aead::{Aad, LessSafeKey, Nonce, UnboundKey, AES_256_GCM};
use ring::rand::{SecureRandom, SystemRandom};
use serde::de::DeserializeOwned;
use serde::Serialize;
use std::sync::{LazyLock, RwLock};
use zeroize::Zeroizing;

const MAGIC: &[u8; 5] = b"MYST1";
const NONCE_LEN: usize = 12;
const KEY_LEN: usize = 32;

static STORAGE_KEY: LazyLock<RwLock<Option<Zeroizing<[u8; KEY_LEN]>>>> =
    LazyLock::new(|| RwLock::new(None));

/// Installs the Keystore-unwrapped 32-byte master key used for encrypting session files.
pub fn set_storage_key(key: [u8; KEY_LEN]) {
    let mut slot = STORAGE_KEY.write().unwrap_or_else(|e| e.into_inner());
    *slot = Some(Zeroizing::new(key));
}

#[cfg(test)]
pub fn clear_storage_key() {
    let mut slot = STORAGE_KEY.write().unwrap_or_else(|e| e.into_inner());
    *slot = None;
}

fn current_key() -> Result<LessSafeKey, SpotifyError> {
    let guard = STORAGE_KEY.read().unwrap_or_else(|e| e.into_inner());
    let raw = guard.as_ref().ok_or_else(|| {
        SpotifyError::Io(std::io::Error::new(
            std::io::ErrorKind::PermissionDenied,
            "Android storage key is not initialized",
        ))
    })?;
    let unbound = UnboundKey::new(&AES_256_GCM, &raw[..]).map_err(|_| {
        SpotifyError::Io(std::io::Error::other("invalid AES-256-GCM storage key"))
    })?;
    Ok(LessSafeKey::new(unbound))
}

/// Encrypts a serializable value using AES-256-GCM with a fresh random nonce.
pub fn encode<T: Serialize>(value: &T) -> Result<Vec<u8>, SpotifyError> {
    let key = current_key()?;
    let mut plain = Zeroizing::new(serde_json::to_vec(value)?);
    let mut nonce_bytes = [0u8; NONCE_LEN];
    SystemRandom::new().fill(&mut nonce_bytes).map_err(|_| {
        SpotifyError::Io(std::io::Error::other("failed generating encryption nonce"))
    })?;
    let nonce = Nonce::assume_unique_for_key(nonce_bytes);
    key.seal_in_place_append_tag(nonce, Aad::from(&MAGIC[..]), &mut *plain)
        .map_err(|_| SpotifyError::Io(std::io::Error::other("session encryption failed")))?;

    let mut out = Vec::with_capacity(MAGIC.len() + NONCE_LEN + plain.len());
    out.extend_from_slice(MAGIC);
    out.extend_from_slice(&nonce_bytes);
    out.extend_from_slice(&plain);
    Ok(out)
}

/// Decrypts an encrypted payload, or falls back to legacy plaintext JSON (`legacy = true`)
/// so callers immediately re-save it encrypted.
pub fn decode<T: DeserializeOwned>(bytes: Vec<u8>) -> Result<(T, bool), SpotifyError> {
    if !bytes.starts_with(MAGIC) {
        let parsed = serde_json::from_slice(&bytes)?;
        return Ok((parsed, true));
    }
    let header_len = MAGIC.len() + NONCE_LEN;
    if bytes.len() <= header_len {
        return Err(SpotifyError::Io(std::io::Error::new(
            std::io::ErrorKind::InvalidData,
            "encrypted session payload is truncated",
        )));
    }
    let key = current_key()?;
    let mut nonce_bytes = [0u8; NONCE_LEN];
    nonce_bytes.copy_from_slice(&bytes[MAGIC.len()..header_len]);
    let mut buf = Zeroizing::new(bytes[header_len..].to_vec());
    let plain = key
        .open_in_place(
            Nonce::assume_unique_for_key(nonce_bytes),
            Aad::from(&MAGIC[..]),
            &mut buf,
        )
        .map_err(|_| {
            SpotifyError::Io(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                "failed decrypting session payload",
            ))
        })?;
    let parsed = serde_json::from_slice(plain)?;
    Ok((parsed, false))
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde::{Deserialize, Serialize};
    use std::sync::Mutex;

    // Serialize tests sharing the process-wide STORAGE_KEY.
    static LOCK: Mutex<()> = Mutex::new(());

    #[derive(Debug, PartialEq, Serialize, Deserialize)]
    struct Sample {
        token: String,
        expires: u64,
    }

    #[test]
    fn round_trip_encrypt_decrypt() {
        let _g = LOCK.lock().unwrap();
        set_storage_key([0x42u8; KEY_LEN]);
        let item = Sample {
            token: "secret-refresh-token".into(),
            expires: 123456,
        };
        let encoded = encode(&item).unwrap();
        assert!(encoded.starts_with(MAGIC));
        assert!(!encoded.windows(6).any(|w| w == b"secret"));

        let (decoded, legacy): (Sample, bool) = decode(encoded).unwrap();
        assert!(!legacy);
        assert_eq!(decoded, item);
    }

    #[test]
    fn rejects_tampered_ciphertext() {
        let _g = LOCK.lock().unwrap();
        set_storage_key([0x19u8; KEY_LEN]);
        let mut encoded = encode(&Sample {
            token: "abc".into(),
            expires: 1,
        })
        .unwrap();
        let last = encoded.len() - 1;
        encoded[last] ^= 0xFF;
        assert!(decode::<Sample>(encoded).is_err());
    }

    #[test]
    fn migrates_legacy_plaintext() {
        let _g = LOCK.lock().unwrap();
        set_storage_key([0x7Au8; KEY_LEN]);
        let raw = serde_json::to_vec(&Sample {
            token: "old".into(),
            expires: 99,
        })
        .unwrap();
        let (decoded, legacy): (Sample, bool) = decode(raw).unwrap();
        assert!(legacy);
        assert_eq!(decoded.token, "old");
    }
}
