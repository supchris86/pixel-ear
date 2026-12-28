// The main window: Pixel Ear's screens. Closing it hides it to the tray.

use tauri::{AppHandle, Emitter, Manager};

pub const LABEL: &str = "main";

pub fn show(app: &AppHandle) {
    let Some(window) = app.get_webview_window(LABEL) else { return };
    let _ = window.unminimize();
    let _ = window.show();
    let _ = window.set_focus();
    // The page refreshes the battery when it comes back.
    let _ = app.emit_to(LABEL, "window:shown", ());
}

pub fn toggle(app: &AppHandle) {
    let Some(window) = app.get_webview_window(LABEL) else { return };
    if window.is_visible().unwrap_or(false) && window.is_focused().unwrap_or(false) {
        let _ = window.hide();
    } else {
        show(app);
    }
}
