//! SQLite-backed history, favourites and schema migrations (AI_RULES R2:
//! storage lives in Rust, not Kotlin).

use rusqlite::{Connection, params};
use std::sync::{Mutex, OnceLock};
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Debug, thiserror::Error)]
pub enum StoreError {
    #[error("store not initialised")]
    NotInitialised,
    #[error("database error: {0}")]
    Database(String),
}

impl From<rusqlite::Error> for StoreError {
    fn from(value: rusqlite::Error) -> Self {
        StoreError::Database(value.to_string())
    }
}

#[derive(Debug, Clone, PartialEq)]
pub struct HistoryEntry {
    pub id: i64,
    pub kind: String,
    pub title: String,
    pub subtitle: String,
    pub created_at_ms: i64,
}

#[derive(Debug, Clone, PartialEq)]
pub struct FavoriteEntry {
    pub kind: String,
    pub item_key: String,
    pub title: String,
}

const SCHEMA_VERSION: i64 = 1;

fn migrate(connection: &Connection) -> Result<(), StoreError> {
    let version: i64 = connection.query_row("PRAGMA user_version", [], |row| row.get(0))?;
    if version > SCHEMA_VERSION {
        return Err(StoreError::Database(format!(
            "database schema {version} is newer than supported {SCHEMA_VERSION}"
        )));
    }
    if version < 1 {
        connection.execute_batch(
            "CREATE TABLE IF NOT EXISTS history (
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 kind TEXT NOT NULL,
                 title TEXT NOT NULL,
                 subtitle TEXT NOT NULL,
                 created_at_ms INTEGER NOT NULL
             );
             CREATE TABLE IF NOT EXISTS favorites (
                 kind TEXT NOT NULL,
                 item_key TEXT NOT NULL,
                 title TEXT NOT NULL,
                 PRIMARY KEY (kind, item_key)
             );
             PRAGMA user_version = 1;",
        )?;
    }
    Ok(())
}

fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

fn add_history(
    connection: &Connection,
    kind: &str,
    title: &str,
    subtitle: &str,
) -> Result<(), StoreError> {
    connection.execute(
        "INSERT INTO history (kind, title, subtitle, created_at_ms) VALUES (?1, ?2, ?3, ?4)",
        params![kind, title, subtitle, now_ms()],
    )?;
    // Keep the local history bounded; the export is the long-term record.
    connection.execute(
        "DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY id DESC LIMIT 500)",
        [],
    )?;
    Ok(())
}

fn list_history(connection: &Connection, limit: u32) -> Result<Vec<HistoryEntry>, StoreError> {
    let mut statement = connection.prepare(
        "SELECT id, kind, title, subtitle, created_at_ms FROM history ORDER BY id DESC LIMIT ?1",
    )?;
    let rows = statement.query_map([limit.max(1)], |row| {
        Ok(HistoryEntry {
            id: row.get(0)?,
            kind: row.get(1)?,
            title: row.get(2)?,
            subtitle: row.get(3)?,
            created_at_ms: row.get(4)?,
        })
    })?;
    Ok(rows.collect::<Result<Vec<_>, _>>()?)
}

fn clear_history(connection: &Connection) -> Result<(), StoreError> {
    connection.execute("DELETE FROM history", [])?;
    Ok(())
}

fn toggle_favorite(
    connection: &Connection,
    kind: &str,
    item_key: &str,
    title: &str,
) -> Result<bool, StoreError> {
    let existing: i64 = connection.query_row(
        "SELECT COUNT(*) FROM favorites WHERE kind = ?1 AND item_key = ?2",
        params![kind, item_key],
        |row| row.get(0),
    )?;
    if existing > 0 {
        connection.execute(
            "DELETE FROM favorites WHERE kind = ?1 AND item_key = ?2",
            params![kind, item_key],
        )?;
        Ok(false)
    } else {
        connection.execute(
            "INSERT INTO favorites (kind, item_key, title) VALUES (?1, ?2, ?3)",
            params![kind, item_key, title],
        )?;
        Ok(true)
    }
}

fn list_favorites(connection: &Connection) -> Result<Vec<FavoriteEntry>, StoreError> {
    let mut statement =
        connection.prepare("SELECT kind, item_key, title FROM favorites ORDER BY kind, title")?;
    let rows = statement.query_map([], |row| {
        Ok(FavoriteEntry {
            kind: row.get(0)?,
            item_key: row.get(1)?,
            title: row.get(2)?,
        })
    })?;
    Ok(rows.collect::<Result<Vec<_>, _>>()?)
}

// ---------------------------------------------------------------------------
// Process-wide handle used by the FFI layer.
// ---------------------------------------------------------------------------

static DB: OnceLock<Mutex<Option<Connection>>> = OnceLock::new();

fn slot() -> &'static Mutex<Option<Connection>> {
    DB.get_or_init(|| Mutex::new(None))
}

fn with_connection<T>(
    operation: impl FnOnce(&Connection) -> Result<T, StoreError>,
) -> Result<T, StoreError> {
    let guard = slot()
        .lock()
        .map_err(|_| StoreError::Database("store lock poisoned".into()))?;
    let connection = guard.as_ref().ok_or(StoreError::NotInitialised)?;
    operation(connection)
}

pub fn init(path: &str) -> Result<(), StoreError> {
    let connection = Connection::open(path)?;
    connection.execute_batch("PRAGMA journal_mode = WAL;")?;
    migrate(&connection)?;
    let mut guard = slot()
        .lock()
        .map_err(|_| StoreError::Database("store lock poisoned".into()))?;
    *guard = Some(connection);
    Ok(())
}

pub fn history_add(kind: &str, title: &str, subtitle: &str) -> Result<(), StoreError> {
    with_connection(|c| add_history(c, kind, title, subtitle))
}

pub fn history_list(limit: u32) -> Result<Vec<HistoryEntry>, StoreError> {
    with_connection(|c| list_history(c, limit))
}

pub fn history_clear() -> Result<(), StoreError> {
    with_connection(clear_history)
}

pub fn favorite_toggle(kind: &str, item_key: &str, title: &str) -> Result<bool, StoreError> {
    with_connection(|c| toggle_favorite(c, kind, item_key, title))
}

pub fn favorite_list() -> Result<Vec<FavoriteEntry>, StoreError> {
    with_connection(list_favorites)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn memory_db() -> Connection {
        let connection = Connection::open_in_memory().unwrap();
        migrate(&connection).unwrap();
        connection
    }

    #[test]
    fn migrates_fresh_database() {
        let connection = memory_db();
        let version: i64 = connection
            .query_row("PRAGMA user_version", [], |row| row.get(0))
            .unwrap();
        assert_eq!(version, 1);
    }

    #[test]
    fn adds_and_lists_history_newest_first() {
        let connection = memory_db();
        add_history(&connection, "ble", "Device A", "AA:BB").unwrap();
        add_history(&connection, "nfc", "Tag", "04:01").unwrap();
        let rows = list_history(&connection, 10).unwrap();
        assert_eq!(rows.len(), 2);
        assert_eq!(rows[0].kind, "nfc");
        assert_eq!(rows[1].title, "Device A");
    }

    #[test]
    fn clears_history() {
        let connection = memory_db();
        add_history(&connection, "wifi", "AP", "-50").unwrap();
        clear_history(&connection).unwrap();
        assert!(list_history(&connection, 10).unwrap().is_empty());
    }

    #[test]
    fn history_is_capped() {
        let connection = memory_db();
        for i in 0..510 {
            add_history(&connection, "ble", &format!("D{i}"), "").unwrap();
        }
        assert_eq!(list_history(&connection, 1000).unwrap().len(), 500);
    }

    #[test]
    fn toggles_favorite() {
        let connection = memory_db();
        assert!(toggle_favorite(&connection, "ble", "AA", "Device").unwrap());
        assert_eq!(list_favorites(&connection).unwrap().len(), 1);
        assert!(!toggle_favorite(&connection, "ble", "AA", "Device").unwrap());
        assert!(list_favorites(&connection).unwrap().is_empty());
    }

    #[test]
    fn rejects_newer_schema() {
        let connection = Connection::open_in_memory().unwrap();
        connection
            .execute_batch("PRAGMA user_version = 99;")
            .unwrap();
        assert!(migrate(&connection).is_err());
    }
}
