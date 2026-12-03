//! Frequentum core domain model, error contract and FFI surface.
//!
//! Boundary rule (AI_RULES R2): this crate must stay free of Android/JNI
//! dependencies. All exported symbols below are consumed through UniFFI.

uniffi::setup_scaffolding!();

use trilink_radio::ParseError as RadioError;

/// Cross-FFI error contract, mirroring `docs/error-contract.md` §2.1.
///
/// Codes are stable once released; add variants instead of renaming them.
#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("parse malformed: {detail}")]
    ParseMalformed { detail: String },

    #[error("ndef too large: need {need_bytes}, capacity {capacity_bytes}")]
    NdefTooLarge {
        need_bytes: u32,
        capacity_bytes: u32,
    },

    #[error("ndef invalid: {detail}")]
    NdefInvalid { detail: String },

    #[error("uri unsupported scheme: {scheme}")]
    UriUnsupported { scheme: String },

    #[error("storage failure: {op}")]
    Storage { op: String },

    #[error("invalid input: {field}")]
    InvalidInput { field: String },
}

fn radio_error(error: RadioError) -> CoreError {
    CoreError::ParseMalformed { detail: error.0 }
}

fn ndef_error(error: trilink_ndef::ParseError) -> CoreError {
    CoreError::NdefInvalid { detail: error.0 }
}

// ---------------------------------------------------------------------------
// Version
// ---------------------------------------------------------------------------

/// Version reported by the Rust core; displayed in the settings screen and
/// used to verify that the native library actually loaded.
#[uniffi::export]
pub fn core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

/// Deliberately failing call kept to exercise the error contract end-to-end.
#[uniffi::export]
pub fn demo_error() -> Result<(), CoreError> {
    Err(CoreError::Storage {
        op: "demo".to_string(),
    })
}

// ---------------------------------------------------------------------------
// BLE advertisement decoding
// ---------------------------------------------------------------------------

#[derive(Debug, Clone, uniffi::Record)]
pub struct BleAdStructure {
    pub key: String,
    pub value: String,
    pub raw_hex: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct BleAdvertisement {
    pub structures: Vec<BleAdStructure>,
    pub local_name: Option<String>,
    pub tx_power: Option<i32>,
    pub flags: Option<u8>,
    pub service_uuids: Vec<String>,
    pub manufacturer_hex: Option<String>,
    pub service_data_hex: Option<String>,
    pub raw_hex: String,
}

#[uniffi::export]
pub fn parse_ble_advertisement(raw: Vec<u8>) -> Result<BleAdvertisement, CoreError> {
    let ad = trilink_radio::parse_advertisement(&raw).map_err(radio_error)?;
    Ok(BleAdvertisement {
        structures: ad
            .structures
            .into_iter()
            .map(|s| BleAdStructure {
                key: s.key,
                value: s.value,
                raw_hex: s.raw_hex,
            })
            .collect(),
        local_name: ad.local_name,
        tx_power: ad.tx_power,
        flags: ad.flags,
        service_uuids: ad.service_uuids,
        manufacturer_hex: ad.manufacturer_hex,
        service_data_hex: ad.service_data_hex,
        raw_hex: ad.raw_hex,
    })
}

#[uniffi::export]
pub fn rssi_ewma(previous: f64, sample: i32) -> f64 {
    trilink_radio::rssi_ewma(previous, sample, 0.35)
}

// ---------------------------------------------------------------------------
// Wi-Fi channel math
// ---------------------------------------------------------------------------

#[derive(Debug, Clone, uniffi::Record)]
pub struct WifiChannelInfo {
    pub channel: u32,
    pub band: String,
    pub center_mhz: u32,
    pub width_mhz: u32,
    pub start_mhz: u32,
    pub end_mhz: u32,
    pub psc: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct WifiNeighbor {
    pub center_mhz: u32,
    pub width_mhz: u32,
    pub weight: f64,
}

#[uniffi::export]
pub fn wifi_channel_info(freq_mhz: u32, width_mhz: u32) -> Result<WifiChannelInfo, CoreError> {
    let info =
        trilink_radio::channel_info(freq_mhz, width_mhz).map_err(|e| CoreError::InvalidInput {
            field: format!("channel {freq_mhz}MHz/{width_mhz}MHz: {}", e.0),
        })?;
    Ok(WifiChannelInfo {
        channel: info.channel,
        band: info.band,
        center_mhz: info.center_mhz,
        width_mhz: info.width_mhz,
        start_mhz: info.start_mhz,
        end_mhz: info.end_mhz,
        psc: info.psc,
    })
}

#[uniffi::export]
pub fn wifi_channels_overlap(
    a_freq_mhz: u32,
    a_width_mhz: u32,
    b_freq_mhz: u32,
    b_width_mhz: u32,
) -> bool {
    let Ok(a) = trilink_radio::channel_info(a_freq_mhz, a_width_mhz) else {
        return false;
    };
    let Ok(b) = trilink_radio::channel_info(b_freq_mhz, b_width_mhz) else {
        return false;
    };
    trilink_radio::channels_overlap(&a, &b)
}

#[uniffi::export]
pub fn wifi_channel_score(
    candidate_freq_mhz: u32,
    candidate_width_mhz: u32,
    neighbors: Vec<WifiNeighbor>,
) -> Result<u32, CoreError> {
    let candidate =
        trilink_radio::channel_info(candidate_freq_mhz, candidate_width_mhz).map_err(|e| {
            CoreError::InvalidInput {
                field: format!("candidate channel: {}", e.0),
            }
        })?;
    let samples: Vec<(u32, u32, f64)> = neighbors
        .into_iter()
        .map(|n| (n.center_mhz, n.width_mhz, n.weight))
        .collect();
    Ok(trilink_radio::channel_score(&candidate, &samples))
}

#[uniffi::export]
pub fn oui_vendor(mac: String) -> String {
    trilink_radio::oui_vendor(&mac).unwrap_or("").to_string()
}

// ---------------------------------------------------------------------------
// NDEF codec
// ---------------------------------------------------------------------------

#[derive(Debug, Clone, uniffi::Record)]
pub struct NdefRecord {
    pub tnf: u32,
    pub tnf_name: String,
    pub type_name: String,
    pub kind: String,
    pub content: String,
    pub language: Option<String>,
    pub uri: Option<String>,
    pub mime: Option<String>,
    pub type_hex: String,
    pub id_hex: String,
    pub payload_hex: String,
    pub nested: Vec<NdefRecord>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct NdefMessage {
    pub records: Vec<NdefRecord>,
    pub raw_hex: String,
    pub byte_len: u32,
}

fn convert_record(record: trilink_ndef::NdefRecordInfo) -> NdefRecord {
    NdefRecord {
        tnf: record.tnf,
        tnf_name: record.tnf_name,
        type_name: record.type_name,
        kind: record.kind,
        content: record.content,
        language: record.language,
        uri: record.uri,
        mime: record.mime,
        type_hex: record.type_hex,
        id_hex: record.id_hex,
        payload_hex: record.payload_hex,
        nested: record.nested.into_iter().map(convert_record).collect(),
    }
}

#[uniffi::export]
pub fn ndef_decode(raw: Vec<u8>) -> Result<NdefMessage, CoreError> {
    let message = trilink_ndef::decode_message(&raw).map_err(ndef_error)?;
    Ok(NdefMessage {
        records: message.records.into_iter().map(convert_record).collect(),
        raw_hex: message.raw_hex,
        byte_len: message.byte_len,
    })
}

#[uniffi::export]
pub fn ndef_encode_text(text: String, language: String, utf16: bool) -> Result<Vec<u8>, CoreError> {
    trilink_ndef::encode_text(&text, &language, utf16).map_err(ndef_error)
}

#[uniffi::export]
pub fn ndef_encode_uri(uri: String) -> Result<Vec<u8>, CoreError> {
    trilink_ndef::encode_uri(&uri).map_err(ndef_error)
}

#[uniffi::export]
pub fn ndef_encode_mime(mime: String, payload: Vec<u8>) -> Result<Vec<u8>, CoreError> {
    trilink_ndef::encode_mime(&mime, &payload).map_err(ndef_error)
}

/// NDEF-level erase payload (a single TNF_EMPTY record).
#[uniffi::export]
pub fn ndef_empty_message() -> Vec<u8> {
    trilink_ndef::encode_empty_message()
}

#[uniffi::export]
pub fn ndef_check_capacity(need_bytes: u32, capacity_bytes: u32) -> Result<(), CoreError> {
    if need_bytes > capacity_bytes {
        Err(CoreError::NdefTooLarge {
            need_bytes,
            capacity_bytes,
        })
    } else {
        Ok(())
    }
}

// ---------------------------------------------------------------------------
// History / favourites (SQLite in trilink-store)
// ---------------------------------------------------------------------------

#[derive(Debug, Clone, uniffi::Record)]
pub struct HistoryEntry {
    pub id: i64,
    pub kind: String,
    pub title: String,
    pub subtitle: String,
    pub created_at_ms: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FavoriteEntry {
    pub kind: String,
    pub item_key: String,
    pub title: String,
}

fn storage_error(operation: &str, error: trilink_store::StoreError) -> CoreError {
    CoreError::Storage {
        op: format!("{operation}: {error}"),
    }
}

#[uniffi::export]
pub fn store_init(path: String) -> Result<(), CoreError> {
    trilink_store::init(&path).map_err(|e| storage_error("init", e))
}

#[uniffi::export]
pub fn store_add_history(kind: String, title: String, subtitle: String) -> Result<(), CoreError> {
    trilink_store::history_add(&kind, &title, &subtitle)
        .map_err(|e| storage_error("history_add", e))
}

#[uniffi::export]
pub fn store_list_history(limit: u32) -> Result<Vec<HistoryEntry>, CoreError> {
    trilink_store::history_list(limit)
        .map(|rows| {
            rows.into_iter()
                .map(|r| HistoryEntry {
                    id: r.id,
                    kind: r.kind,
                    title: r.title,
                    subtitle: r.subtitle,
                    created_at_ms: r.created_at_ms,
                })
                .collect()
        })
        .map_err(|e| storage_error("history_list", e))
}

#[uniffi::export]
pub fn store_clear_history() -> Result<(), CoreError> {
    trilink_store::history_clear().map_err(|e| storage_error("history_clear", e))
}

#[uniffi::export]
pub fn store_toggle_favorite(
    kind: String,
    item_key: String,
    title: String,
) -> Result<bool, CoreError> {
    trilink_store::favorite_toggle(&kind, &item_key, &title)
        .map_err(|e| storage_error("favorite_toggle", e))
}

#[uniffi::export]
pub fn store_list_favorites() -> Result<Vec<FavoriteEntry>, CoreError> {
    trilink_store::favorite_list()
        .map(|rows| {
            rows.into_iter()
                .map(|r| FavoriteEntry {
                    kind: r.kind,
                    item_key: r.item_key,
                    title: r.title,
                })
                .collect()
        })
        .map_err(|e| storage_error("favorite_list", e))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_version_is_not_empty() {
        assert!(!core_version().is_empty());
        assert_eq!(core_version(), env!("CARGO_PKG_VERSION"));
    }

    #[test]
    fn demo_error_returns_storage_error() {
        match demo_error() {
            Err(CoreError::Storage { op }) => assert_eq!(op, "demo"),
            other => panic!("expected CoreError::Storage, got {other:?}"),
        }
    }

    #[test]
    fn ble_parse_maps_to_contract() {
        let ad = parse_ble_advertisement(vec![0x02, 0x01, 0x06]).unwrap();
        assert_eq!(ad.flags, Some(6));
        let error = parse_ble_advertisement(vec![0x05, 0x09, b'A']).unwrap_err();
        assert!(matches!(error, CoreError::ParseMalformed { .. }));
    }

    #[test]
    fn wifi_channel_maps_errors() {
        let info = wifi_channel_info(2412, 20).unwrap();
        assert_eq!(info.channel, 1);
        assert!(matches!(
            wifi_channel_info(2412, 80),
            Err(CoreError::InvalidInput { .. })
        ));
        assert!(wifi_channels_overlap(2412, 20, 2417, 20));
        assert!(!wifi_channels_overlap(2412, 20, 2437, 20));
    }

    #[test]
    fn wifi_score_prefers_quiet_channels() {
        let quiet = wifi_channel_score(2412, 20, vec![]).unwrap();
        let busy = wifi_channel_score(
            2412,
            20,
            vec![WifiNeighbor {
                center_mhz: 2412,
                width_mhz: 20,
                weight: 1.0,
            }],
        )
        .unwrap();
        assert_eq!(quiet, 100);
        assert!(busy < quiet);
    }

    #[test]
    fn ndef_round_trip_maps_to_contract() {
        let raw = ndef_encode_text("hello".into(), "en".into(), false).unwrap();
        let message = ndef_decode(raw).unwrap();
        assert_eq!(message.records[0].content, "hello");
        assert!(matches!(
            ndef_decode(vec![0xFF]),
            Err(CoreError::NdefInvalid { .. })
        ));
    }

    #[test]
    fn capacity_check_maps_to_ndef_too_large() {
        assert!(ndef_check_capacity(4, 8).is_ok());
        match ndef_check_capacity(8, 4) {
            Err(CoreError::NdefTooLarge {
                need_bytes,
                capacity_bytes,
            }) => {
                assert_eq!(need_bytes, 8);
                assert_eq!(capacity_bytes, 4);
            }
            other => panic!("unexpected {other:?}"),
        }
    }
}
