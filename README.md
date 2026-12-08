# SystemKiller

Android power tool that works through **Shizuku** (ADB-level access, no root) or **root**
(Magisk / KernelSU / su).

`com.justalive.systemkiller` · Android 12.0+ (API 31+) · English / Русский · Material 3 UI

## Features

- **App disabler** – enable or disable any installed app (`pm enable` / `pm disable-user`),
  with search and filters (all / system / user / disabled). Boot-critical packages get an
  extra warning.
- **Restore all** – re-enable every app disabled for user 0 with one tap.
- **APK export** – long-press an app to copy its base and split APKs to
  `Downloads/SystemKillerBackup/<package>/`, copy the package name or open app info.
- **Terminal** – run `adb shell` commands with command history and output.
- **File explorer** – browse system folders, preview text files, export files to Downloads
  and copy paths.
- **Process stopper** – list running processes, search them and stop one. Root mode sends
  `kill -9`; on Shizuku it falls back to `am force-stop`. If you stopped an important
  system process, reboot the device.
- **Logs** – every action with a Done/Error status and the reason of the error; errors are
  highlighted in red.
- **Access check** – on launch the app checks Shizuku/root access and shows a dismissible
  banner if neither is available.
- **Themes and language** – light / dark / system theme, English or Russian.
- **First-run warning** – a safety notice before using the tool.

## Access modes

- **Shizuku** – install Shizuku, start it via wireless debugging, then grant permission in
  the app settings.
- **Root** – grant superuser access to SystemKiller in Magisk, KernelSU or a similar
  manager.

Both modes are used through the same shell: Shizuku runs commands as the `shell` user,
root runs them as `su`.

## Build

Requirements: JDK 17, Android SDK with `platforms;android-34` and `build-tools;34.0.0`.

```sh
ANDROID_SDK=/path/to/android-sdk ./build.sh
```

The script compiles resources with `aapt2`, compiles Java, dexes with `d8`, aligns and
signs the APK with a debug key.

## Safety

SystemKiller can disable system components and run commands as root. Disabling critical
packages may make the device unbootable or cut off access to your data. Use at your own
risk.

## Credits

Uses the [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (MIT License).
