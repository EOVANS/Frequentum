//! TriLink core domain model, error contract and FFI surface.
//!
//! Boundary rule (AI_RULES R2): this crate must stay free of Android/JNI
//! dependencies. All exported symbols below are consumed through UniFFI.

uniffi::setup_scaffolding!();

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

/// Version reported by the Rust core; displayed by the Phase 0 shell.
///
/// The version is copied to the generated Kotlin binding, so it can be used
/// to verify that the native library actually loaded.
#[uniffi::export]
pub fn core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

/// Deliberately failing call used by Phase 0 to exercise the error contract
/// end-to-end (Rust error -> UniFFI exception -> TriLinkError -> UI state).
#[uniffi::export]
pub fn demo_error() -> Result<(), CoreError> {
    Err(CoreError::Storage {
        op: "demo".to_string(),
    })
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
}
