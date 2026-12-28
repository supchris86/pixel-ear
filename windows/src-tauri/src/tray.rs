// Tray icon: left click opens Pixel Ear, right click opens a menu. The tooltip shows the battery.

use tauri::{
    image::Image,
    menu::{CheckMenuItem, Menu, MenuItem, PredefinedMenuItem},
    tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent},
    AppHandle, Emitter, Manager, Wry,
};

use crate::{login_item, platform, window};

const TRAY_ID: &str = "main";
const OPEN: &str = "open";
const NOISE_ANC: &str = "noise-anc";
const NOISE_TRANSPARENCY: &str = "noise-transparency";
const NOISE_OFF: &str = "noise-off";
const OPEN_AT_LOGIN: &str = "open-at-login";
const QUIT: &str = "quit";

struct TrayMenu {
    open_at_login: CheckMenuItem<Wry>,
}

pub fn create(app: &AppHandle) -> tauri::Result<()> {
    let open = MenuItem::with_id(app, OPEN, "Open Pixel Ear", true, None::<&str>)?;
    let anc = MenuItem::with_id(app, NOISE_ANC, "Noise cancelling", true, None::<&str>)?;
    let transparency = MenuItem::with_id(app, NOISE_TRANSPARENCY, "Transparency", true, None::<&str>)?;
    let off = MenuItem::with_id(app, NOISE_OFF, "Noise control off", true, None::<&str>)?;
    let open_at_login = CheckMenuItem::with_id(
        app, OPEN_AT_LOGIN, platform::LOGIN_ITEM_LABEL, login_item::is_supported(), login_item::is_enabled(), None::<&str>,
    )?;
    let quit = MenuItem::with_id(app, QUIT, "Quit Pixel Ear", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[
        &open,
        &PredefinedMenuItem::separator(app)?,
        &anc, &transparency, &off,
        &PredefinedMenuItem::separator(app)?,
        &open_at_login,
        &quit,
    ])?;
    app.manage(TrayMenu { open_at_login });

    let (icon, _) = platform::tray_icon();
    TrayIconBuilder::with_id(TRAY_ID)
        .icon(Image::from_bytes(icon)?)
        .tooltip("Pixel Ear")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. } = event {
                window::toggle(tray.app_handle());
            }
        })
        .build(app)?;
    Ok(())
}

pub fn handle_menu_event(app: &AppHandle, id: &str) {
    match id {
        OPEN => window::show(app),
        // The page owns the earbuds' state, so it carries these out.
        NOISE_ANC => { let _ = app.emit_to(window::LABEL, "tray:noise", "anc"); }
        NOISE_TRANSPARENCY => { let _ = app.emit_to(window::LABEL, "tray:noise", "transparency"); }
        NOISE_OFF => { let _ = app.emit_to(window::LABEL, "tray:noise", "off"); }
        OPEN_AT_LOGIN => {
            let item = &app.state::<TrayMenu>().open_at_login;
            login_item::set_enabled(item.is_checked().unwrap_or(false));
            let _ = item.set_checked(login_item::is_enabled());
        }
        QUIT => app.exit(0),
        _ => {}
    }
}

pub fn set_tooltip(app: &AppHandle, text: &str) {
    if let Some(tray) = app.tray_by_id(TRAY_ID) {
        let _ = tray.set_tooltip(Some(text));
    }
}
