//! NDEF message/record codec, RTD support and capacity computation.
//!
//! Pure data logic only (AI_RULES R2): no Android/JNI dependency.

use std::fmt;

#[derive(Debug, Clone, PartialEq)]
pub struct ParseError(pub String);

impl fmt::Display for ParseError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{}", self.0)
    }
}

impl std::error::Error for ParseError {}

#[derive(Debug, Clone, PartialEq)]
pub struct NdefRecordInfo {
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
    pub nested: Vec<NdefRecordInfo>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct NdefMessageInfo {
    pub records: Vec<NdefRecordInfo>,
    pub raw_hex: String,
    pub byte_len: u32,
}

#[derive(Debug, Clone)]
struct PendingRecord {
    tnf: u8,
    record_type: Vec<u8>,
    id: Vec<u8>,
    payload: Vec<u8>,
}

const TNF_EMPTY: u8 = 0x00;
const TNF_WELL_KNOWN: u8 = 0x01;
const TNF_MIME: u8 = 0x02;
const TNF_ABSOLUTE_URI: u8 = 0x03;
const TNF_EXTERNAL: u8 = 0x04;
const TNF_UNKNOWN: u8 = 0x05;
const TNF_UNCHANGED: u8 = 0x06;
const TNF_RESERVED: u8 = 0x07;

pub const URI_PREFIXES: [&str; 36] = [
    "",
    "http://www.",
    "https://www.",
    "http://",
    "https://",
    "tel:",
    "mailto:",
    "ftp://anonymous:anonymous@",
    "ftp://ftp.",
    "ftps://",
    "sftp://",
    "smb://",
    "nfs://",
    "ftp://",
    "dav://",
    "news:",
    "telnet://",
    "imap:",
    "rtsp://",
    "urn:",
    "pop:",
    "sip:",
    "sips:",
    "tftp:",
    "btspp://",
    "btl2cap://",
    "btgoep://",
    "tcpobex://",
    "irdaobex://",
    "file://",
    "urn:epc:id:",
    "urn:epc:tag:",
    "urn:epc:pat:",
    "urn:epc:raw:",
    "urn:epc:",
    "urn:nfc:",
];

fn hex(bytes: &[u8]) -> String {
    bytes
        .iter()
        .map(|b| format!("{b:02X}"))
        .collect::<Vec<_>>()
        .join(" ")
}

fn tnf_name(tnf: u8) -> &'static str {
    match tnf {
        TNF_EMPTY => "empty",
        TNF_WELL_KNOWN => "well-known",
        TNF_MIME => "mime",
        TNF_ABSOLUTE_URI => "absolute-uri",
        TNF_EXTERNAL => "external",
        TNF_UNKNOWN => "unknown",
        TNF_UNCHANGED => "unchanged",
        _ => "reserved",
    }
}

fn decode_text_payload(payload: &[u8]) -> Result<(String, String), ParseError> {
    if payload.is_empty() {
        return Err(ParseError("RTD Text record has no status byte".into()));
    }
    let status = payload[0];
    let lang_len = (status & 0x3F) as usize;
    if 1 + lang_len > payload.len() {
        return Err(ParseError("RTD Text language code exceeds payload".into()));
    }
    let language = String::from_utf8_lossy(&payload[1..1 + lang_len]).to_string();
    let body = &payload[1 + lang_len..];
    let text = if status & 0x80 != 0 {
        decode_utf16le(body)
    } else {
        String::from_utf8_lossy(body).to_string()
    };
    Ok((language, text))
}

fn decode_utf16le(bytes: &[u8]) -> String {
    let mut units: Vec<u16> = bytes
        .as_chunks::<2>()
        .0
        .iter()
        .map(|c| u16::from_le_bytes(*c))
        .collect();
    if units.first() == Some(&0xFEFF) {
        units.remove(0);
    }
    String::from_utf16_lossy(&units)
}

fn decode_uri_payload(payload: &[u8]) -> Result<String, ParseError> {
    if payload.is_empty() {
        return Err(ParseError("RTD URI record has no prefix byte".into()));
    }
    let prefix = URI_PREFIXES
        .get(payload[0] as usize)
        .copied()
        .ok_or_else(|| ParseError(format!("unknown URI prefix code 0x{:02X}", payload[0])))?;
    Ok(format!(
        "{prefix}{}",
        String::from_utf8_lossy(&payload[1..])
    ))
}

fn basic_record(tnf: u8, record_type: Vec<u8>, id: Vec<u8>, payload: Vec<u8>) -> NdefRecordInfo {
    NdefRecordInfo {
        tnf: tnf as u32,
        tnf_name: tnf_name(tnf).to_string(),
        type_name: String::from_utf8_lossy(&record_type).to_string(),
        kind: "unknown".into(),
        content: hex(&payload),
        language: None,
        uri: None,
        mime: None,
        type_hex: hex(&record_type),
        id_hex: hex(&id),
        payload_hex: hex(&payload),
        nested: Vec::new(),
    }
}

fn decode_record(tnf: u8, record_type: &[u8], id: &[u8], payload: &[u8]) -> NdefRecordInfo {
    let mut info = basic_record(tnf, record_type.to_vec(), id.to_vec(), payload.to_vec());

    match tnf {
        TNF_EMPTY => {
            info.kind = "empty".into();
            info.content = String::new();
        }
        TNF_WELL_KNOWN => match record_type {
            b"T" => {
                info.kind = "text".into();
                match decode_text_payload(payload) {
                    Ok((lang, text)) => {
                        info.language = Some(lang);
                        info.content = text;
                    }
                    Err(e) => info.content = format!("decode error: {}", e.0),
                }
            }
            b"U" => {
                info.kind = "uri".into();
                match decode_uri_payload(payload) {
                    Ok(uri) => {
                        info.uri = Some(uri.clone());
                        info.content = uri;
                    }
                    Err(e) => info.content = format!("decode error: {}", e.0),
                }
            }
            b"Sp" => {
                info.kind = "smart_poster".into();
                match decode_message(payload) {
                    Ok(nested) => {
                        info.content = nested
                            .records
                            .first()
                            .map(|r| r.content.clone())
                            .unwrap_or_else(|| "Smart poster".to_string());
                        info.nested = nested.records;
                    }
                    Err(e) => info.content = format!("decode error: {}", e.0),
                }
            }
            _ => {
                info.kind = "well_known".into();
                info.content = String::from_utf8_lossy(payload).to_string();
            }
        },
        TNF_MIME => {
            let mime = String::from_utf8_lossy(record_type).to_string();
            info.kind = "mime".into();
            info.mime = Some(mime.clone());
            info.content =
                if mime.starts_with("text/") || mime.contains("json") || mime.contains("xml") {
                    String::from_utf8_lossy(payload).to_string()
                } else {
                    hex(payload)
                };
        }
        TNF_ABSOLUTE_URI => {
            info.kind = "absolute_uri".into();
            let uri = String::from_utf8_lossy(payload).to_string();
            info.uri = Some(uri.clone());
            info.content = uri;
        }
        TNF_EXTERNAL => {
            info.kind = "external".into();
            info.content = format!(
                "{}: {}",
                String::from_utf8_lossy(record_type),
                String::from_utf8_lossy(payload)
            );
        }
        _ => {
            info.kind = "unknown".into();
        }
    }

    info
}

/// Decodes a raw NDEF message. Chunked records are reassembled.
pub fn decode_message(raw: &[u8]) -> Result<NdefMessageInfo, ParseError> {
    if raw.is_empty() {
        return Err(ParseError("empty NDEF message".into()));
    }

    let mut offset = 0usize;
    let mut records: Vec<NdefRecordInfo> = Vec::new();
    let mut pending: Option<PendingRecord> = None;
    let mut saw_me = false;
    let mut record_index = 0usize;

    while offset < raw.len() {
        if offset + 2 > raw.len() {
            return Err(ParseError(format!(
                "truncated record header at offset {offset}"
            )));
        }
        let header = raw[offset];
        offset += 1;
        let me = header & 0x40 != 0;
        let cf = header & 0x20 != 0;
        let sr = header & 0x10 != 0;
        let il = header & 0x08 != 0;
        let tnf = header & 0x07;

        if tnf == TNF_RESERVED {
            return Err(ParseError("reserved TNF value 0x07".into()));
        }
        if record_index == 0 && header & 0x80 == 0 {
            return Err(ParseError("first record is missing the MB flag".into()));
        }

        let type_len = raw[offset] as usize;
        offset += 1;

        let payload_len = if sr {
            if offset + 1 > raw.len() {
                return Err(ParseError("truncated short payload length".into()));
            }
            let len = raw[offset] as usize;
            offset += 1;
            len
        } else {
            if offset + 4 > raw.len() {
                return Err(ParseError("truncated payload length".into()));
            }
            let len = u32::from_be_bytes([
                raw[offset],
                raw[offset + 1],
                raw[offset + 2],
                raw[offset + 3],
            ]) as usize;
            offset += 4;
            if len > 8 * 1024 * 1024 {
                return Err(ParseError(format!("payload too large: {len} bytes")));
            }
            len
        };

        let id_len = if il {
            if offset + 1 > raw.len() {
                return Err(ParseError("truncated ID length".into()));
            }
            let len = raw[offset] as usize;
            offset += 1;
            len
        } else {
            0
        };

        let needed = type_len + id_len + payload_len;
        if offset + needed > raw.len() {
            return Err(ParseError(format!(
                "truncated record body at offset {offset}: need {needed} bytes, {} available",
                raw.len() - offset
            )));
        }
        let record_type = raw[offset..offset + type_len].to_vec();
        offset += type_len;
        let id = raw[offset..offset + id_len].to_vec();
        offset += id_len;
        let payload = raw[offset..offset + payload_len].to_vec();
        offset += payload_len;

        match pending.take() {
            None => {
                if cf {
                    pending = Some(PendingRecord {
                        tnf,
                        record_type,
                        id,
                        payload,
                    });
                } else {
                    records.push(decode_record(tnf, &record_type, &id, &payload));
                }
            }
            Some(mut current) => {
                if tnf != current.tnf || record_type != current.record_type {
                    return Err(ParseError(
                        "chunked record type does not match the first chunk".into(),
                    ));
                }
                current.payload.extend_from_slice(&payload);
                if cf {
                    pending = Some(current);
                } else {
                    records.push(decode_record(
                        current.tnf,
                        &current.record_type,
                        &current.id,
                        &current.payload,
                    ));
                }
            }
        }

        record_index += 1;
        if me {
            saw_me = true;
            break;
        }
    }

    if pending.is_some() {
        return Err(ParseError(
            "chunked record is missing its final chunk".into(),
        ));
    }
    if !saw_me {
        return Err(ParseError("message is missing the ME flag".into()));
    }

    Ok(NdefMessageInfo {
        records,
        raw_hex: hex(raw),
        byte_len: raw.len() as u32,
    })
}

fn short_record_header(tnf: u8, short: bool) -> u8 {
    0x80 | 0x40 | (if short { 0x10 } else { 0 }) | (tnf & 0x07)
}

fn encode_record(tnf: u8, record_type: &[u8], payload: &[u8]) -> Result<Vec<u8>, ParseError> {
    if record_type.len() > 255 {
        return Err(ParseError("record type exceeds 255 bytes".into()));
    }
    let short = payload.len() < 256;
    let mut out = Vec::with_capacity(payload.len() + record_type.len() + 8);
    out.push(short_record_header(tnf, short));
    out.push(record_type.len() as u8);
    if short {
        out.push(payload.len() as u8);
    } else {
        out.extend_from_slice(&(payload.len() as u32).to_be_bytes());
    }
    out.extend_from_slice(record_type);
    out.extend_from_slice(payload);
    Ok(out)
}

/// Encodes a Well-known Text record. `utf16` selects UTF-16LE + BOM.
pub fn encode_text(text: &str, language: &str, utf16: bool) -> Result<Vec<u8>, ParseError> {
    if language.len() > 63 {
        return Err(ParseError("language code exceeds 63 bytes".into()));
    }
    if !language.is_ascii() {
        return Err(ParseError("language code must be ASCII".into()));
    }
    let mut payload = Vec::new();
    let status = (language.len() as u8) | if utf16 { 0x80 } else { 0x00 };
    payload.push(status);
    payload.extend_from_slice(language.as_bytes());
    if utf16 {
        payload.extend_from_slice(&[0xFF, 0xFE]);
        for unit in text.encode_utf16() {
            payload.extend_from_slice(&unit.to_le_bytes());
        }
    } else {
        payload.extend_from_slice(text.as_bytes());
    }
    encode_record(TNF_WELL_KNOWN, b"T", &payload)
}

/// Encodes a Well-known URI record using the NFC Forum prefix table.
pub fn encode_uri(uri: &str) -> Result<Vec<u8>, ParseError> {
    if uri.is_empty() {
        return Err(ParseError("URI must not be empty".into()));
    }
    let mut best_index = 0usize;
    let mut best_len = 0usize;
    for (index, prefix) in URI_PREFIXES.iter().enumerate().skip(1) {
        if uri.starts_with(prefix) && prefix.len() > best_len {
            best_index = index;
            best_len = prefix.len();
        }
    }
    let mut payload = vec![best_index as u8];
    payload.extend_from_slice(&uri.as_bytes()[best_len..]);
    encode_record(TNF_WELL_KNOWN, b"U", &payload)
}

pub fn encode_mime(mime: &str, payload: &[u8]) -> Result<Vec<u8>, ParseError> {
    if mime.is_empty() || !mime.contains('/') {
        return Err(ParseError("invalid MIME type".into()));
    }
    if !mime.is_ascii() {
        return Err(ParseError("MIME type must be ASCII".into()));
    }
    encode_record(TNF_MIME, mime.as_bytes(), payload)
}

/// An empty NDEF message used for the NDEF-level erase (TNF_EMPTY record).
pub fn encode_empty_message() -> Vec<u8> {
    vec![0xD0, 0x00, 0x00]
}

#[cfg(test)]
mod tests {
    use super::*;

    fn text_message(text: &str) -> Vec<u8> {
        encode_text(text, "zh", false).unwrap()
    }

    #[test]
    fn decodes_text_record() {
        let raw = text_message("你好 NFC");
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records.len(), 1);
        assert_eq!(msg.records[0].kind, "text");
        assert_eq!(msg.records[0].content, "你好 NFC");
        assert_eq!(msg.records[0].language.as_deref(), Some("zh"));
    }

    #[test]
    fn decodes_utf16_text() {
        let raw = encode_text("Hello 世界", "en", true).unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].content, "Hello 世界");
    }

    #[test]
    fn decodes_uri_with_prefix() {
        let raw = encode_uri("https://example.com/a").unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "uri");
        assert_eq!(msg.records[0].uri.as_deref(), Some("https://example.com/a"));
    }

    #[test]
    fn decodes_uri_without_prefix() {
        let raw = encode_uri("gemini://example.com").unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].content, "gemini://example.com");
    }

    #[test]
    fn all_uri_prefixes_round_trip() {
        for (index, prefix) in URI_PREFIXES.iter().enumerate() {
            let uri = format!("{prefix}test/path");
            let encoded = encode_uri(&uri).unwrap();
            assert_eq!(encoded[4], index as u8, "prefix index for {prefix}");
            let decoded = decode_message(&encoded).unwrap();
            assert_eq!(decoded.records[0].content, uri);
        }
    }

    #[test]
    fn decodes_mime_text() {
        let raw = encode_mime("text/plain", b"hello mime").unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "mime");
        assert_eq!(msg.records[0].content, "hello mime");
    }

    #[test]
    fn decodes_binary_mime_as_hex() {
        let raw = encode_mime("application/octet-stream", &[0x00, 0xFF]).unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].content, "00 FF");
    }

    #[test]
    fn rejects_empty_mime() {
        assert!(encode_mime("", b"x").is_err());
        assert!(encode_mime("invalid", b"x").is_err());
    }

    #[test]
    fn decodes_empty_message() {
        let raw = encode_empty_message();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "empty");
        assert!(msg.records[0].content.is_empty());
    }

    #[test]
    fn rejects_empty_input() {
        assert!(decode_message(&[]).is_err());
    }

    #[test]
    fn rejects_truncated_header() {
        assert!(decode_message(&[0xD1]).is_err());
    }

    #[test]
    fn rejects_truncated_payload() {
        assert!(decode_message(&[0xD1, 0x01, 0x05, b'T', b'a']).is_err());
    }

    #[test]
    fn rejects_missing_mb() {
        let mut raw = text_message("x");
        raw[0] &= 0x7F;
        assert!(decode_message(&raw).is_err());
    }

    #[test]
    fn rejects_missing_me() {
        let mut raw = text_message("x");
        raw[0] &= 0xBF;
        assert!(decode_message(&raw).is_err());
    }

    #[test]
    fn rejects_reserved_tnf() {
        assert!(decode_message(&[0xD7, 0x00, 0x00]).is_err());
    }

    #[test]
    fn decodes_long_record() {
        let text = "a".repeat(300);
        let raw = encode_text(&text, "en", false).unwrap();
        assert!(raw.len() > 300);
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].content, text);
    }

    #[test]
    fn decodes_multiple_records() {
        let mut raw = encode_text("one", "en", false).unwrap();
        let second = encode_uri("https://example.com").unwrap();
        raw[0] &= 0xBF;
        raw.extend_from_slice(&second);
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records.len(), 2);
        assert_eq!(msg.records[0].content, "one");
        assert_eq!(msg.records[1].kind, "uri");
    }

    #[test]
    fn reassembles_chunked_text() {
        // First chunk: MB|CF|SR, TNF well-known, type "T", payload = status + lang.
        let mut raw = vec![
            0x80 | 0x20 | 0x10 | 0x01,
            0x01,
            0x03,
            b'T',
            0x02,
            b'e',
            b'n',
        ];
        // Final chunk: ME|SR, same TNF/type, payload = text body "hi".
        raw.extend_from_slice(&[0x40 | 0x10 | 0x01, 0x01, 0x02, b'T', b'h', b'i']);
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records.len(), 1);
        assert_eq!(msg.records[0].content, "hi");
    }

    #[test]
    fn rejects_chunk_without_final() {
        let raw = vec![0x80 | 0x20 | 0x10, 0x01, 0x03, b'T', 0x02, b'e', b'n'];
        assert!(decode_message(&raw).is_err());
    }

    #[test]
    fn rejects_chunk_type_mismatch() {
        let mut raw = vec![0x80 | 0x20 | 0x10, 0x01, 0x03, b'T', 0x02, b'e', b'n'];
        raw.extend_from_slice(&[0x40 | 0x10 | 0x01, 0x01, 0x02, b'U', b'h', b'i']);
        assert!(decode_message(&raw).is_err());
    }

    #[test]
    fn decodes_smart_poster() {
        let nested = encode_uri("https://example.com").unwrap();
        let raw = encode_record(TNF_WELL_KNOWN, b"Sp", &nested).unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "smart_poster");
        assert_eq!(msg.records[0].nested.len(), 1);
        assert_eq!(msg.records[0].content, "https://example.com");
    }

    #[test]
    fn decodes_external_type() {
        let raw = encode_record(TNF_EXTERNAL, b"com.example:test", b"payload").unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "external");
        assert!(msg.records[0].content.contains("payload"));
    }

    #[test]
    fn decodes_absolute_uri() {
        let raw = encode_record(TNF_ABSOLUTE_URI, b"", b"https://example.com/abs").unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].kind, "absolute_uri");
        assert_eq!(msg.records[0].content, "https://example.com/abs");
    }

    #[test]
    fn text_language_too_long_is_rejected() {
        let lang = "x".repeat(64);
        assert!(encode_text("hi", &lang, false).is_err());
    }

    #[test]
    fn non_ascii_language_is_rejected() {
        assert!(encode_text("hi", "中文", false).is_err());
    }

    #[test]
    fn empty_text_is_allowed() {
        let raw = encode_text("", "en", false).unwrap();
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.records[0].content, "");
    }

    #[test]
    fn byte_len_matches_raw() {
        let raw = text_message("size");
        let msg = decode_message(&raw).unwrap();
        assert_eq!(msg.byte_len as usize, raw.len());
    }
}
