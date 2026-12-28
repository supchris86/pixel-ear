// Windows: the system accent colour, the taskbar theme and the
// "start with Windows" entry.

use windows_registry::CURRENT_USER;

pub const NAME: &str = "windows";
/// Label of the start-at-login item in the tray menu.
pub const LOGIN_ITEM_LABEL: &str = "Start with Windows";

const RUN_KEY: &str = r"Software\Microsoft\Windows\CurrentVersion\Run";
/// Also removed by the uninstaller: keep in step with windows/installer-hooks.nsh.
const RUN_VALUE: &str = "PixelEar";
const DWM_KEY: &str = r"Software\Microsoft\Windows\DWM";
const THEME_KEY: &str = r"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize";
/// Windows' default accent blue, used if the user's colour can't be read.
const DEFAULT_ACCENT: &str = "#0078d4";

/// The user's accent colour as #rrggbb.
pub fn accent_color() -> String {
    // Stored as 0xAABBGGRR.
    match CURRENT_USER.open(DWM_KEY).and_then(|key| key.get_u32("AccentColor")) {
        Ok(abgr) => {
            format!("#{:02x}{:02x}{:02x}", abgr & 0xff, (abgr >> 8) & 0xff, (abgr >> 16) & 0xff)
        }
        Err(_) => DEFAULT_ACCENT.into(),
    }
}

/// The tray icon and whether it is a template image (macOS only).
/// Windows doesn't tint tray icons, so pick the one that contrasts with the
/// taskbar: dark logo on a light taskbar, white logo on a dark one.
pub fn tray_icon() -> (&'static [u8], bool) {
    let light_taskbar = CURRENT_USER
        .open(THEME_KEY)
        .and_then(|key| key.get_u32("SystemUsesLightTheme"))
        .is_ok_and(|value| value != 0);
    if light_taskbar {
        (include_bytes!("../../icons/tray-windows-dark.png"), false)
    } else {
        (include_bytes!("../../icons/tray-windows-light.png"), false)
    }
}

pub fn login_item_supported() -> bool {
    true
}

/// True for a copy put in place by the installer, which leaves its
/// uninstaller next to the app. A portable exe run from Downloads isn't one.
pub fn is_installed_copy() -> bool {
    std::env::current_exe()
        .ok()
        .and_then(|exe| exe.parent().map(|dir| dir.join("uninstall.exe").exists()))
        .unwrap_or(false)
}

/// True if Windows is set to start this copy of the app at sign-in.
pub fn login_item_enabled() -> bool {
    let Some(command) = run_command() else { return false };
    CURRENT_USER
        .open(RUN_KEY)
        .and_then(|key| key.get_string(RUN_VALUE))
        .is_ok_and(|value| value.eq_ignore_ascii_case(&command))
}

pub fn set_login_item_enabled(enabled: bool) -> Result<(), String> {
    let key = CURRENT_USER.create(RUN_KEY).map_err(|err| err.to_string())?;
    if enabled {
        let command = run_command().ok_or("could not find the app's own path")?;
        key.set_string(RUN_VALUE, command).map_err(|err| err.to_string())
    } else {
        match key.remove_value(RUN_VALUE) {
            // Already absent is fine.
            Ok(()) | Err(_) => Ok(()),
        }
    }
}

/// The quoted path Windows runs at sign-in.
fn run_command() -> Option<String> {
    let exe = std::env::current_exe().ok()?;
    Some(format!("\"{}\" --startup", exe.display()))
}
