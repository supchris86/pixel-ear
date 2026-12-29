// PC features around the earbuds (Windows; elsewhere these do nothing):
//   - which app is in front, for per-app profiles ("pc:foreground" events with the program's file name),
//   - waking up from sleep ("pc:resume"), so the earbuds reconnect straight away,
//   - keeping Windows in stereo: turning the earbuds' Hands-Free service off on this PC, so an app opening the
//     microphone can't drop music to low-quality headset sound.
//
// The foreground watcher and the Hands-Free switch follow Nothing X for Windows by Raatul (MIT,
// github.com/itsraatul/nothing-x-windows).

use tauri::{AppHandle, State};

use crate::bridge::Bridge;

/// Starts the watcher thread (once, at launch).
pub fn start(app: &AppHandle) {
    #[cfg(windows)]
    windows_impl::start(app.clone());
    #[cfg(not(windows))]
    let _ = app;
}

/// Turns the earbuds' Hands-Free service off (`locked`) or back on, for the connected earbuds.
#[tauri::command]
pub fn set_stereo_lock(bridge: State<Bridge>, locked: bool) -> Result<(), String> {
    let address = bridge
        .connection()
        .and_then(|c| c.get("address").and_then(|a| a.as_str()).map(str::to_owned))
        .ok_or_else(|| "Connect your earbuds first.".to_string())?;
    #[cfg(windows)]
    return windows_impl::set_hands_free(&address, !locked);
    #[cfg(not(windows))]
    {
        let _ = (address, locked);
        Err("Only available on Windows.".into())
    }
}

/// Asks the Bluetooth transport to look for the earbuds right away (the window was opened, the PC woke up).
#[tauri::command]
pub fn bridge_wake(bridge: State<Bridge>) {
    bridge.wake();
}

#[cfg(windows)]
mod windows_impl {
    use std::{
        mem::size_of,
        thread,
        time::{Duration, SystemTime},
    };

    use tauri::{AppHandle, Emitter, Manager};
    use windows::{
        core::{GUID, PWSTR},
        Win32::{
            Devices::Bluetooth::{
                BluetoothFindDeviceClose, BluetoothFindFirstDevice, BluetoothFindNextDevice,
                BluetoothSetServiceState, BLUETOOTH_DEVICE_INFO, BLUETOOTH_DEVICE_SEARCH_PARAMS,
                BLUETOOTH_SERVICE_DISABLE, BLUETOOTH_SERVICE_ENABLE,
            },
            Foundation::{CloseHandle, HANDLE},
            System::Threading::{
                OpenProcess, QueryFullProcessImageNameW, PROCESS_NAME_WIN32, PROCESS_QUERY_LIMITED_INFORMATION,
            },
            UI::WindowsAndMessaging::{GetForegroundWindow, GetWindowThreadProcessId},
        },
    };

    use crate::bridge::Bridge;

    /// Bluetooth Hands-Free profile (HFP, 0x111E).
    const HANDS_FREE: GUID = GUID::from_u128(0x0000111E_0000_1000_8000_00805F9B34FB);
    const TICK: Duration = Duration::from_secs(1);
    /// A tick that took this much longer than asked means the PC was asleep.
    const SLEPT: Duration = Duration::from_secs(20);

    pub fn start(app: AppHandle) {
        thread::spawn(move || {
            let mut last_pid = 0u32;
            let mut last_exe = String::new();
            let mut before = SystemTime::now();
            loop {
                thread::sleep(TICK);
                let now = SystemTime::now();
                if now.duration_since(before).is_ok_and(|gap| gap > TICK + SLEPT) {
                    // Woke up: the old Bluetooth channel is gone even if Windows hasn't said so yet.
                    app.state::<Bridge>().resumed();
                    let _ = app.emit("pc:resume", ());
                    last_pid = 0;
                    last_exe.clear();
                }
                before = now;

                let Some(pid) = foreground_pid() else { continue };
                if pid == last_pid {
                    continue;
                }
                last_pid = pid;
                let Some(exe) = process_name(pid) else { continue };
                if exe != last_exe {
                    last_exe = exe.clone();
                    let _ = app.emit("pc:foreground", exe);
                }
            }
        });
    }

    fn foreground_pid() -> Option<u32> {
        let window = unsafe { GetForegroundWindow() };
        if window.0.is_null() {
            return None;
        }
        let mut pid = 0u32;
        unsafe { GetWindowThreadProcessId(window, Some(&mut pid)) };
        (pid != 0).then_some(pid)
    }

    /// The program's file name ("Spotify.exe"), or None for Pixel Ear itself and programs it may not look at.
    fn process_name(pid: u32) -> Option<String> {
        let handle = unsafe { OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, false, pid) }.ok()?;
        let mut buffer = [0u16; 512];
        let mut length = buffer.len() as u32;
        let read = unsafe { QueryFullProcessImageNameW(handle, PROCESS_NAME_WIN32, PWSTR(buffer.as_mut_ptr()), &mut length) };
        unsafe {
            let _ = CloseHandle(handle);
        }
        if read.is_err() || length == 0 {
            return None;
        }
        let path = String::from_utf16_lossy(&buffer[..length as usize]);
        let name = path.rsplit(['\\', '/']).next().unwrap_or(&path).to_string();
        // Opening Pixel Ear to change a profile mustn't count as leaving the app.
        let own = std::env::current_exe().ok().and_then(|p| p.file_name().map(|n| n.to_string_lossy().into_owned()));
        if own.is_some_and(|own| own.eq_ignore_ascii_case(&name)) {
            return None;
        }
        Some(name)
    }

    /// Turns the Hands-Free service of the paired device at `address` (AA-BB-CC-DD-EE-FF) on or off.
    pub fn set_hands_free(address: &str, enabled: bool) -> Result<(), String> {
        let device = find_device(address).ok_or_else(|| "Windows doesn't list these earbuds as paired.".to_string())?;
        let flag = if enabled { BLUETOOTH_SERVICE_ENABLE } else { BLUETOOTH_SERVICE_DISABLE };
        let status = unsafe { BluetoothSetServiceState(None, &device, &HANDS_FREE, flag) };
        if status == 0 {
            Ok(())
        } else {
            Err(format!("Windows didn't allow the change (error {status}). Close apps using the earbuds' microphone and try again."))
        }
    }

    fn find_device(address: &str) -> Option<BLUETOOTH_DEVICE_INFO> {
        let params = BLUETOOTH_DEVICE_SEARCH_PARAMS {
            dwSize: size_of::<BLUETOOTH_DEVICE_SEARCH_PARAMS>() as u32,
            fReturnAuthenticated: true.into(),
            fReturnRemembered: true.into(),
            fReturnUnknown: false.into(),
            fReturnConnected: true.into(),
            fIssueInquiry: false.into(),
            cTimeoutMultiplier: 0,
            hRadio: HANDLE::default(),
        };
        let blank = || BLUETOOTH_DEVICE_INFO { dwSize: size_of::<BLUETOOTH_DEVICE_INFO>() as u32, ..Default::default() };
        let mut info = blank();
        let search = unsafe { BluetoothFindFirstDevice(&params, &mut info) }.ok()?;
        let mut found = None;
        loop {
            if format_address(unsafe { info.Address.Anonymous.ullLong }).eq_ignore_ascii_case(address) {
                found = Some(info);
                break;
            }
            info = blank();
            if unsafe { BluetoothFindNextDevice(search, &mut info) }.is_err() {
                break;
            }
        }
        unsafe {
            let _ = BluetoothFindDeviceClose(search);
        }
        found
    }

    /// Same format as the bridge's: AA-BB-CC-DD-EE-FF.
    fn format_address(address: u64) -> String {
        let bytes = address.to_be_bytes();
        bytes[2..].iter().map(|b| format!("{b:02X}")).collect::<Vec<_>>().join("-")
    }
}
