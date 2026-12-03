//! BLE advertisement parsing, Wi-Fi channel math, OUI lookup and RSSI stats.
//!
//! Pure data logic only (AI_RULES R2): no Android/JNI dependency.

use std::fmt;

// ---------------------------------------------------------------------------
// BLE advertisement parsing
// ---------------------------------------------------------------------------

/// A single AD structure decoded for display.
#[derive(Debug, Clone, PartialEq)]
pub struct AdStructure {
    /// Stable machine key ("flags", "local_name", "uuid16", ...); the UI maps
    /// it to a localized title.
    pub key: String,
    /// Human readable decoded value (data, not localized labels).
    pub value: String,
    /// Raw bytes of the whole structure, lowercase hex.
    pub raw_hex: String,
}

#[derive(Debug, Clone, PartialEq)]
pub struct AdPayload {
    pub structures: Vec<AdStructure>,
    pub local_name: Option<String>,
    pub tx_power: Option<i32>,
    pub flags: Option<u8>,
    pub service_uuids: Vec<String>,
    pub manufacturer_hex: Option<String>,
    pub service_data_hex: Option<String>,
    pub raw_hex: String,
}

#[derive(Debug, Clone, PartialEq)]
pub struct ParseError(pub String);

impl fmt::Display for ParseError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{}", self.0)
    }
}

impl std::error::Error for ParseError {}

fn hex(bytes: &[u8]) -> String {
    let mut s = String::with_capacity(bytes.len() * 3);
    for (i, b) in bytes.iter().enumerate() {
        if i > 0 {
            s.push(' ');
        }
        s.push_str(&format!("{b:02X}"));
    }
    s
}

fn uuid16_name(uuid: u16) -> &'static str {
    match uuid {
        0x1800 => "Generic Access",
        0x1801 => "Generic Attribute",
        0x180A => "Device Information",
        0x180D => "Heart Rate",
        0x180F => "Battery Service",
        0x1812 => "Human Interface Device",
        0x1813 => "Scan Parameters",
        0x181A => "Environmental Sensing",
        0x181C => "User Data",
        0x1826 => "Fitness Machine",
        0xFE9F => "Google",
        0xFEAA => "Eddystone",
        0xFE59 => "Nordic DFU",
        _ => "",
    }
}

fn uuid128_from_le(bytes: &[u8]) -> String {
    let mut rev = bytes.to_vec();
    rev.reverse();
    let h = rev
        .iter()
        .map(|b| format!("{b:02X}"))
        .collect::<Vec<_>>()
        .join("");
    format!(
        "{}-{}-{}-{}-{}",
        &h[0..8],
        &h[8..12],
        &h[12..16],
        &h[16..20],
        &h[20..32]
    )
}

pub fn company_name(id: u16) -> &'static str {
    match id {
        0x0006 => "Microsoft",
        0x004C => "Apple",
        0x0075 => "Samsung",
        0x0087 => "Garmin",
        0x00E0 => "Google",
        0x00D8 => "Fitbit",
        0x0157 => "Xiaomi",
        0x027D => "Huawei",
        0x038F => "Anker",
        0x0499 => "Ruuvi",
        _ => "",
    }
}

fn flag_text(flags: u8) -> String {
    let mut parts = Vec::new();
    if flags & 0x01 != 0 {
        parts.push("LE limited discoverable");
    }
    if flags & 0x02 != 0 {
        parts.push("LE general discoverable");
    }
    if flags & 0x04 != 0 {
        parts.push("BR/EDR not supported");
    }
    if flags & 0x08 != 0 {
        parts.push("simultaneous LE + BR/EDR");
    }
    if flags & 0x10 != 0 {
        parts.push("simultaneous controller");
    }
    if parts.is_empty() {
        format!("0x{flags:02X}")
    } else {
        format!("0x{flags:02X} ({})", parts.join(", "))
    }
}

/// Parses a raw BLE advertisement (the `ScanRecord` byte blob) into structures.
///
/// Malformed input never panics: it returns a descriptive [ParseError].
pub fn parse_advertisement(raw: &[u8]) -> Result<AdPayload, ParseError> {
    if raw.is_empty() {
        return Err(ParseError("empty advertisement".to_string()));
    }

    let mut structures = Vec::new();
    let mut local_name = None;
    let mut tx_power = None;
    let mut flags = None;
    let mut service_uuids = Vec::new();
    let mut manufacturer_hex = None;
    let mut service_data_hex = None;

    let mut offset = 0usize;
    while offset < raw.len() {
        let len = raw[offset] as usize;
        if len == 0 {
            // Zero length terminates the meaningful structures (padding).
            break;
        }
        if offset + 1 + len > raw.len() {
            return Err(ParseError(format!(
                "truncated AD structure at offset {offset}: declared {len} bytes, {} available",
                raw.len() - offset - 1
            )));
        }
        let ad_type = raw[offset + 1];
        let data = &raw[offset + 2..offset + 1 + len];
        let raw_hex = hex(&raw[offset..offset + 1 + len]);

        match ad_type {
            0x01 => {
                let value = data.first().copied().unwrap_or(0);
                flags = Some(value);
                structures.push(AdStructure {
                    key: "flags".into(),
                    value: flag_text(value),
                    raw_hex,
                });
            }
            0x02 | 0x03 => {
                for chunk in data.as_chunks::<2>().0 {
                    let uuid = u16::from_le_bytes([chunk[0], chunk[1]]);
                    let name = uuid16_name(uuid);
                    let text = if name.is_empty() {
                        format!("0x{uuid:04X}")
                    } else {
                        format!("0x{uuid:04X} ({name})")
                    };
                    service_uuids.push(format!("0x{uuid:04X}"));
                    structures.push(AdStructure {
                        key: "uuid16".into(),
                        value: text,
                        raw_hex: raw_hex.clone(),
                    });
                }
            }
            0x04 | 0x05 => {
                for chunk in data.as_chunks::<4>().0 {
                    let uuid = u32::from_le_bytes([chunk[0], chunk[1], chunk[2], chunk[3]]);
                    structures.push(AdStructure {
                        key: "uuid32".into(),
                        value: format!("0x{uuid:08X}"),
                        raw_hex: raw_hex.clone(),
                    });
                }
            }
            0x06 | 0x07 => {
                for chunk in data.as_chunks::<16>().0 {
                    let uuid = uuid128_from_le(chunk);
                    service_uuids.push(uuid.clone());
                    structures.push(AdStructure {
                        key: "uuid128".into(),
                        value: uuid,
                        raw_hex: raw_hex.clone(),
                    });
                }
            }
            0x08 | 0x09 => {
                let name = String::from_utf8_lossy(data).to_string();
                if ad_type == 0x09 || local_name.is_none() {
                    local_name = Some(name.clone());
                }
                structures.push(AdStructure {
                    key: "local_name".into(),
                    value: name,
                    raw_hex,
                });
            }
            0x0A => {
                let value = data.first().copied().unwrap_or(0) as i8 as i32;
                tx_power = Some(value);
                structures.push(AdStructure {
                    key: "tx_power".into(),
                    value: format!("{value} dBm"),
                    raw_hex,
                });
            }
            0x16 => {
                if data.len() >= 2 {
                    let uuid = u16::from_le_bytes([data[0], data[1]]);
                    let payload = hex(&data[2..]);
                    let text = if payload.is_empty() {
                        format!("0x{uuid:04X}")
                    } else {
                        format!("0x{uuid:04X}: {payload}")
                    };
                    if service_data_hex.is_none() {
                        service_data_hex = Some(hex(data));
                    }
                    structures.push(AdStructure {
                        key: "service_data16".into(),
                        value: text,
                        raw_hex,
                    });
                }
            }
            0x20 => {
                if data.len() >= 4 {
                    let uuid = u32::from_le_bytes([data[0], data[1], data[2], data[3]]);
                    let payload = hex(&data[4..]);
                    structures.push(AdStructure {
                        key: "service_data32".into(),
                        value: format!("0x{uuid:08X}: {payload}"),
                        raw_hex,
                    });
                }
            }
            0x21 => {
                if data.len() >= 16 {
                    let uuid = uuid128_from_le(&data[0..16]);
                    let payload = hex(&data[16..]);
                    structures.push(AdStructure {
                        key: "service_data128".into(),
                        value: format!("{uuid}: {payload}"),
                        raw_hex,
                    });
                }
            }
            0xFF => {
                if data.len() >= 2 {
                    let company = u16::from_le_bytes([data[0], data[1]]);
                    let name = company_name(company);
                    let payload = hex(&data[2..]);
                    let text = if name.is_empty() {
                        format!("0x{company:04X}: {payload}")
                    } else {
                        format!("{name} (0x{company:04X}): {payload}")
                    };
                    if manufacturer_hex.is_none() {
                        manufacturer_hex = Some(hex(data));
                    }
                    structures.push(AdStructure {
                        key: "manufacturer".into(),
                        value: text,
                        raw_hex,
                    });
                }
            }
            0x24 => {
                structures.push(AdStructure {
                    key: "uri".into(),
                    value: String::from_utf8_lossy(data).to_string(),
                    raw_hex,
                });
            }
            other => {
                structures.push(AdStructure {
                    key: "unknown".into(),
                    value: format!("type 0x{other:02X}: {}", hex(data)),
                    raw_hex,
                });
            }
        }

        offset += 1 + len;
    }

    if structures.is_empty() {
        return Err(ParseError("no AD structures decoded".to_string()));
    }

    Ok(AdPayload {
        structures,
        local_name,
        tx_power,
        flags,
        service_uuids,
        manufacturer_hex,
        service_data_hex,
        raw_hex: hex(raw),
    })
}

// ---------------------------------------------------------------------------
// Wi-Fi channel math
// ---------------------------------------------------------------------------

#[derive(Debug, Clone, PartialEq)]
pub struct ChannelInfo {
    pub channel: u32,
    pub band: String,
    pub center_mhz: u32,
    pub width_mhz: u32,
    pub start_mhz: u32,
    pub end_mhz: u32,
    pub psc: bool,
}

fn lookup_5ghz_channel(freq: u32) -> Option<u32> {
    const TABLE: &[(u32, u32)] = &[
        (5180, 36),
        (5200, 40),
        (5220, 44),
        (5240, 48),
        (5260, 52),
        (5280, 56),
        (5300, 60),
        (5320, 64),
        (5500, 100),
        (5520, 104),
        (5540, 108),
        (5560, 112),
        (5580, 116),
        (5600, 120),
        (5620, 124),
        (5640, 128),
        (5660, 132),
        (5680, 136),
        (5700, 140),
        (5720, 144),
        (5745, 149),
        (5765, 153),
        (5785, 157),
        (5805, 161),
        (5825, 165),
        (5845, 169),
        (5865, 173),
        (5885, 177),
    ];
    TABLE.iter().find(|(f, _)| *f == freq).map(|(_, ch)| *ch)
}

pub fn channel_info(freq_mhz: u32, width_mhz: u32) -> Result<ChannelInfo, ParseError> {
    if width_mhz == 0 || width_mhz > 320 || !width_mhz.is_multiple_of(20) {
        return Err(ParseError(format!(
            "unsupported channel width {width_mhz} MHz"
        )));
    }

    let (channel, band, psc) = if (2400..=2500).contains(&freq_mhz) {
        let channel = if freq_mhz == 2484 {
            14
        } else if freq_mhz >= 2412 && (freq_mhz - 2407).is_multiple_of(5) {
            (freq_mhz - 2407) / 5
        } else {
            return Err(ParseError(format!("invalid 2.4 GHz frequency {freq_mhz}")));
        };
        if channel > 14 {
            return Err(ParseError(format!("invalid 2.4 GHz channel {channel}")));
        }
        if width_mhz > 40 {
            return Err(ParseError(format!(
                "2.4 GHz channel {channel} does not support {width_mhz} MHz"
            )));
        }
        (channel, "2.4G", false)
    } else if (4900..=5925).contains(&freq_mhz) {
        let channel = lookup_5ghz_channel(freq_mhz)
            .ok_or_else(|| ParseError(format!("unknown 5 GHz center frequency {freq_mhz}")))?;
        if width_mhz > 160 {
            return Err(ParseError(format!(
                "5 GHz channel {channel} does not support {width_mhz} MHz"
            )));
        }
        // 5 GHz PSC is a 6 GHz concept; keep false.
        (channel, "5G", false)
    } else if (5950..=7125).contains(&freq_mhz) {
        if !(freq_mhz - 5950).is_multiple_of(5) {
            return Err(ParseError(format!("invalid 6 GHz frequency {freq_mhz}")));
        }
        let channel = (freq_mhz - 5950) / 5;
        if !(1..=233).contains(&channel) {
            return Err(ParseError(format!("invalid 6 GHz channel {channel}")));
        }
        (channel, "6G", channel % 4 == 1)
    } else {
        return Err(ParseError(format!("unsupported frequency {freq_mhz} MHz")));
    };

    let half = width_mhz / 2;
    Ok(ChannelInfo {
        channel,
        band: band.to_string(),
        center_mhz: freq_mhz,
        width_mhz,
        start_mhz: freq_mhz.saturating_sub(half),
        end_mhz: freq_mhz + half,
        psc,
    })
}

pub fn channels_overlap(a: &ChannelInfo, b: &ChannelInfo) -> bool {
    a.start_mhz < b.end_mhz && b.start_mhz < a.end_mhz
}

/// 0..100 interference score for `candidate` given overlapping APs.
/// `weights` are (center MHz, width MHz, signal weight 0..1).
pub fn channel_score(candidate: &ChannelInfo, neighbors: &[(u32, u32, f64)]) -> u32 {
    let mut penalty = 0.0f64;
    for &(center, width, weight) in neighbors {
        if let Ok(info) = channel_info(center, width.max(20))
            && channels_overlap(candidate, &info)
        {
            let overlap = (candidate.end_mhz.min(info.end_mhz)
                - candidate.start_mhz.max(info.start_mhz)) as f64;
            let ratio = (overlap / candidate.width_mhz as f64).clamp(0.0, 1.0);
            let same_channel = info.channel == candidate.channel;
            penalty += ratio * weight * if same_channel { 100.0 } else { 60.0 };
        }
    }
    (100.0 - penalty).clamp(0.0, 100.0) as u32
}

// ---------------------------------------------------------------------------
// OUI lookup
// ---------------------------------------------------------------------------

fn parse_oui(mac: &str) -> Option<u32> {
    let cleaned: String = mac
        .chars()
        .filter(|c| c.is_ascii_hexdigit())
        .collect::<String>()
        .to_ascii_uppercase();
    if cleaned.len() < 6 {
        return None;
    }
    u32::from_str_radix(&cleaned[0..6], 16).ok()
}

pub fn oui_vendor(mac: &str) -> Option<&'static str> {
    let oui = parse_oui(mac)?;
    match oui {
        0x000C29 => Some("VMware"),
        0x001A11 => Some("Google"),
        0x001B63 => Some("Apple"),
        0x001E52 => Some("Apple"),
        0x001F3B => Some("Intel"),
        0x0022FB => Some("Intel"),
        0x00248C => Some("ASUS"),
        0x0026BB => Some("Apple"),
        0x00306E => Some("HP"),
        0x0050F2 => Some("Microsoft"),
        0x0050C2 => Some("IEEE Registration Authority"),
        0x00E04C => Some("Realtek"),
        0x041E64 => Some("Apple"),
        0x08F4AB => Some("Apple"),
        0x0C4DE9 => Some("Apple"),
        0x101C0C => Some("Apple"),
        0x14CC20 => Some("TP-Link"),
        0x18E7F4 => Some("Apple"),
        0x1C1AC0 => Some("Apple"),
        0x20C9D0 => Some("Apple"),
        0x28C68E => Some("Netgear"),
        0x2C3033 => Some("Netgear"),
        0x2C3AE8 => Some("ESP32"),
        0x30B5C2 => Some("TP-Link"),
        0x34EAE7 => Some("Samsung"),
        0x3C5A37 => Some("Samsung"),
        0x3C7C3F => Some("Apple"),
        0x40A6B7 => Some("Netgear"),
        0x44D9E7 => Some("Ubiquiti"),
        0x4C3275 => Some("Apple"),
        0x50C7BF => Some("TP-Link"),
        0x5C514F => Some("Apple"),
        0x60A4D0 => Some("Samsung"),
        0x640980 => Some("Xiaomi"),
        0x6C8DC1 => Some("Apple"),
        0x70CD60 => Some("Apple"),
        0x74ACB9 => Some("Ubiquiti"),
        0x78D6F0 => Some("Samsung"),
        0x7C11BE => Some("Apple"),
        0x7CDD90 => Some("Shenzhen"),
        0x84FCAC => Some("Apple"),
        0x88C9D0 => Some("LG"),
        0x8C8590 => Some("Apple"),
        0x94E9EE => Some("Intel"),
        0x98F181 => Some("Samsung"),
        0x9C5CF9 => Some("Sony"),
        0xA0C9A0 => Some("Murata"),
        0xA4C361 => Some("Apple"),
        0xA85BB0 => Some("Samsung"),
        0xB0BE76 => Some("TP-Link"),
        0xB827EB => Some("Raspberry Pi"),
        0xBCAEC5 => Some("Apple"),
        0xC0EEFB => Some("Ubiquiti"),
        0xC82A14 => Some("Apple"),
        0xD850E6 => Some("ASUS"),
        0xDC2C6E => Some("Routerboard"),
        0xE0CBBC => Some("Cisco"),
        0xE4F8EF => Some("Samsung"),
        0xEC086B => Some("Apple"),
        0xF01898 => Some("Apple"),
        0xF4F5D8 => Some("Apple"),
        0xF8FFC2 => Some("Apple"),
        0xFCECDA => Some("Ubiquiti"),
        _ => None,
    }
}

// ---------------------------------------------------------------------------
// RSSI statistics
// ---------------------------------------------------------------------------

/// Exponentially weighted moving average, `alpha` clamped to 0..1.
pub fn rssi_ewma(previous: f64, sample: i32, alpha: f64) -> f64 {
    let alpha = alpha.clamp(0.0, 1.0);
    previous + alpha * (sample as f64 - previous)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_flags_and_name() {
        let raw = [0x02, 0x01, 0x06, 0x05, 0x09, b'T', b'e', b's', b't'];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.flags, Some(0x06));
        assert_eq!(ad.local_name.as_deref(), Some("Test"));
        assert_eq!(ad.structures.len(), 2);
    }

    #[test]
    fn parses_16bit_uuids() {
        let raw = [0x05, 0x03, 0x0F, 0x18, 0x0A, 0x18];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.service_uuids, vec!["0x180F", "0x180A"]);
        assert_eq!(ad.structures.len(), 2);
    }

    #[test]
    fn parses_manufacturer_data() {
        let raw = [0x06, 0xFF, 0x4C, 0x00, 0x02, 0x15, 0xAA];
        let ad = parse_advertisement(&raw).unwrap();
        assert!(ad.manufacturer_hex.unwrap().starts_with("4C 00"));
        assert!(ad.structures[0].value.contains("Apple"));
    }

    #[test]
    fn parses_tx_power_as_signed() {
        let raw = [0x02, 0x0A, 0xF4];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.tx_power, Some(-12));
    }

    #[test]
    fn rejects_truncated_structure() {
        let err = parse_advertisement(&[0x05, 0x09, b'A']).unwrap_err();
        assert!(err.0.contains("truncated"));
    }

    #[test]
    fn rejects_empty() {
        assert!(parse_advertisement(&[]).is_err());
    }

    #[test]
    fn stops_at_zero_padding() {
        let raw = [0x02, 0x01, 0x06, 0x00, 0x00];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.structures.len(), 1);
    }

    #[test]
    fn keeps_unknown_structures() {
        let raw = [0x03, 0x7F, 0xAA, 0xBB];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.structures[0].key, "unknown");
    }

    #[test]
    fn parses_128bit_uuid_little_endian() {
        let mut raw = vec![0x11, 0x07];
        let mut uuid: Vec<u8> = (0..16).collect();
        raw.append(&mut uuid);
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.structures[0].key, "uuid128");
        assert_eq!(
            ad.structures[0].value,
            "0F0E0D0C-0B0A-0908-0706-050403020100"
        );
    }

    #[test]
    fn parses_service_data() {
        let raw = [0x06, 0x16, 0xAA, 0xFE, 0x10, 0x20, 0x30];
        let ad = parse_advertisement(&raw).unwrap();
        assert_eq!(ad.service_data_hex.as_deref(), Some("AA FE 10 20 30"));
    }

    #[test]
    fn ignores_short_service_data_payload() {
        let raw = [0x02, 0x16, 0xAA];
        assert!(parse_advertisement(&raw).is_err());
    }

    #[test]
    fn channel_24ghz() {
        let info = channel_info(2412, 20).unwrap();
        assert_eq!(info.channel, 1);
        assert_eq!(info.band, "2.4G");
        assert_eq!(info.start_mhz, 2402);
        assert_eq!(info.end_mhz, 2422);
    }

    #[test]
    fn channel_5ghz() {
        let info = channel_info(5180, 80).unwrap();
        assert_eq!(info.channel, 36);
        assert_eq!(info.band, "5G");
        assert_eq!(info.start_mhz, 5140);
    }

    #[test]
    fn channel_6ghz_psc() {
        let info = channel_info(5955, 160).unwrap();
        assert_eq!(info.channel, 1);
        assert_eq!(info.band, "6G");
        assert!(info.psc);
    }

    #[test]
    fn channel_6ghz_non_psc() {
        let info = channel_info(5975, 20).unwrap();
        assert_eq!(info.channel, 5);
        assert!(info.psc);
        let info = channel_info(5965, 20).unwrap();
        assert_eq!(info.channel, 3);
        assert!(!info.psc);
        assert!(channel_info(5935, 20).is_err());
    }

    #[test]
    fn rejects_bad_width() {
        assert!(channel_info(2412, 0).is_err());
        assert!(channel_info(2412, 80).is_err());
        assert!(channel_info(5180, 320).is_err());
    }

    #[test]
    fn rejects_unknown_frequency() {
        assert!(channel_info(1234, 20).is_err());
    }

    #[test]
    fn overlap_detection() {
        let a = channel_info(2412, 20).unwrap();
        let b = channel_info(2437, 20).unwrap();
        let c = channel_info(2417, 20).unwrap();
        assert!(!channels_overlap(&a, &b));
        assert!(channels_overlap(&a, &c));
    }

    #[test]
    fn channel_score_penalizes_overlap() {
        let candidate = channel_info(2412, 20).unwrap();
        let quiet = channel_score(&candidate, &[]);
        let busy = channel_score(&candidate, &[(2412, 20, 1.0)]);
        assert_eq!(quiet, 100);
        assert!(busy < quiet);
    }

    #[test]
    fn oui_lookup() {
        assert_eq!(oui_vendor("B8:27:EB:01:02:03"), Some("Raspberry Pi"));
        assert_eq!(oui_vendor("b8-27-eb-01-02-03"), Some("Raspberry Pi"));
        assert_eq!(oui_vendor("00:00:00:00:00:00"), None);
        assert_eq!(oui_vendor("bad"), None);
    }

    #[test]
    fn ewma_behaves() {
        assert_eq!(rssi_ewma(0.0, 100, 1.0), 100.0);
        assert_eq!(rssi_ewma(100.0, 0, 0.0), 100.0);
        assert_eq!(rssi_ewma(50.0, 100, 0.5), 75.0);
    }
}
