// Pixel Ear for Windows: the app shell.
//
// A window with the same screens as Pixel Ear on Android, and a tray icon that keeps the earbuds' battery a hover
// away. The earbud logic and the UI live in the web view (../web); this shell provides the window, the tray, start
// with Windows and the Bluetooth RFCOMM channel (bridge/winsock.rs).
//
// Built from Nothing X for Mac and Windows by Yash Raut (MIT, github.com/yashraut362/nothing-x-mac); the
// shortcuts, per-app profiles and stereo lock follow Nothing X for Windows by Raatul (MIT,
// github.com/itsraatul/nothing-x-windows).

#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod bridge;
mod commands;
mod login_item;
mod pc;
mod platform;
mod tray;
mod window;

use tauri::{Manager, RunEvent, WindowEvent};

fn main() {
    let builder = tauri::Builder::default();
    // A second launch brings the running window forward instead.
    #[cfg(windows)]
    let builder = builder.plugin(tauri_plugin_single_instance::init(|app, _args, _| window::show(app)));

    let app = builder
        .plugin(tauri_plugin_opener::init())
        // Keyboard shortcuts that work in any app (Settings → Keyboard shortcuts); the page registers them.
        .plugin(tauri_plugin_global_shortcut::Builder::new().build())
        .invoke_handler(tauri::generate_handler![
            commands::init,
            commands::set_tooltip,
            commands::open_url,
            commands::quit,
            commands::bridge_connection,
            commands::bridge_write,
            pc::set_stereo_lock,
            pc::bridge_wake,
        ])
        .on_menu_event(|app, event| tray::handle_menu_event(app, event.id().as_ref()))
        .on_window_event(|window, event| {
            // Closing the window keeps Pixel Ear in the tray (Quit is in the tray menu).
            if let WindowEvent::CloseRequested { api, .. } = event {
                if window.label() == window::LABEL {
                    api.prevent_close();
                    let _ = window.hide();
                }
            }
        })
        .setup(|app| {
            let handle = app.handle().clone();
            login_item::enable_on_first_run(&handle);
            app.manage(bridge::Bridge::start(&handle));
            pc::start(&handle);
            tray::create(&handle)?;
            // Started with Windows: stay in the tray. Opened by the user: show the window.
            if !std::env::args().any(|a| a == "--startup") {
                window::show(&handle);
            }
            Ok(())
        })
        .build(tauri::generate_context!())
        .expect("failed to start Pixel Ear");

    app.run(|app, event| {
        // Close the Bluetooth channel cleanly; otherwise the earbuds keep it open and refuse the next connection.
        if let RunEvent::Exit = event {
            app.state::<bridge::Bridge>().stop();
        }
    });
}
