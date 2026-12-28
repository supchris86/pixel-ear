// Commands the web view calls (see web/platform/nx.js).

use serde::Serialize;
use serde_json::Value;
use tauri::{AppHandle, State};
use tauri_plugin_opener::OpenerExt;

use crate::{bridge::Bridge, platform, tray};

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InitInfo {
    app_version: String,
    /// System accent colour as #rrggbb (the page builds its colours from it, like Material You on Android).
    accent: String,
}

#[tauri::command]
pub fn init(app: AppHandle) -> InitInfo {
    InitInfo { app_version: app.package_info().version.to_string(), accent: platform::accent_color() }
}

#[tauri::command]
pub fn set_tooltip(app: AppHandle, text: String) {
    tray::set_tooltip(&app, &text);
}

/// Opens a web page (https only) in the default browser, or Windows' Bluetooth settings.
#[tauri::command]
pub fn open_url(app: AppHandle, url: String) {
    if !url.starts_with("https://") && url != "ms-settings:bluetooth" {
        return;
    }
    if let Err(err) = app.opener().open_url(&url, None::<&str>) {
        eprintln!("[shell] could not open {url}: {err}");
    }
}

#[tauri::command]
pub fn quit(app: AppHandle) {
    app.exit(0);
}

/// The connected earbuds ({ name, address }), or null.
#[tauri::command]
pub fn bridge_connection(bridge: State<Bridge>) -> Option<Value> {
    bridge.connection()
}

/// Sends raw bytes (hex) to the earbuds.
#[tauri::command]
pub fn bridge_write(bridge: State<Bridge>, hex: String) {
    bridge.write(&hex);
}
