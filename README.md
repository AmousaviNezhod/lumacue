# LumaCue for Android

An experimental, offline Bluetooth LE controller for one film light at a time. Version 0.2.0 has an English interface, an unfiltered scanner, live sliders and four virtual fixtures. Requires Android 8 or later.

[Get the 0.2.0 test APK](https://github.com/AmousaviNezhod/lumacue/releases/download/v0.2.0/LumaCue-0.2.0.apk) · [Release notes](https://github.com/AmousaviNezhod/lumacue/releases/tag/v0.2.0)

## Try it without hardware

Tap **Try demo lights** and choose a bi-color spot, soft panel, LED tube or daylight spot. Move the intensity slider or tap + and −. **Live** sends changes as you move. Choose **2 s**, **5 s** or **10 s** to start a dimmer fade when you release the slider. **Stop fade** stops further steps. **Temperature** is live on the three bi-color demos. Each demo simulates a single fixture and does not use Bluetooth.

## Connect a light

1. Power on the fixture, enable Bluetooth and disconnect other lighting apps. Keep the fixture in CCT mode when testing color temperature.
2. Tap **Scan for lights** and grant Nearby devices access. Android 8–11 requires Location permission and Location switched on for scanning.
3. The 15-second scan lists BLE advertisements that Android reports, including unnamed devices. Search for a name or the last four address digits. **Likely lights only** uses service and name hints such as Forza, FC, FS, PavoSlim, PavoTube, Alien, Nanlux and NEEWER. The default list also includes unrelated devices.
4. Choose your own light. **Inspect** lists services and characteristics without sending light commands. **Connect** checks for a usable control channel. The app does not set an initial output on connection.
5. Start with a small change away from a live take. Use **Report** to see the last requests and replies. Check the physical output before relying on a setting. Leaving the app disconnects, cancels pending changes and stops further fade steps. It does not restore the previous brightness.

## Compatibility

Discovery and control are separate. A fixture name, a BLE icon or support in the manufacturer's app cannot establish protocol compatibility. Some fixtures stop advertising while connected or require a bridge. Raw 2.4 GHz radio fixtures cannot be discovered by this BLE scanner alone.

| Connection | Behavior in 0.2.0 |
| --- | --- |
| Legacy Nanlite UART | Checks the service, write and notification channels and a valid brightness reply, regardless of advertised name. Intensity 0–100%, live adjustments and timed fades. Temperature requires its own valid reply. The UI offers 2700–7500 K in 50 K steps. Observe your fixture's own limits. |
| Legacy NEEWER SNL | Experimental send-only profile for SNL480, SNL530, SNL660, SNL960, SNL1320 and SNL1920. Requires the matching model name and writable SNL channel. Live intensity 0–100% and temperature 3200–5600 K in 100 K steps. No readback or timed fades. |
| Mesh only or unrecognized service | Service inspection and report only. No provisioning or lighting commands. |
| Broadcast only | Listed with signal strength. No connection attempt. |

The public UART reference describes a PavoTube II 6C. Other Nanlite fixtures can be tried if they expose the same protocol. No physical lights have been verified with this build. Firmware and mode can affect behavior. There is no group control, camera link or background automation in this version.

## How live control works

While a write is in flight, the most recent slider value replaces older pending values. The controller spaces writes and requests a fresh reading after input settles on UART. A white dot marks the last reported setting. A transport acknowledgement alone never counts as a fixture reading. Invalid or missing replies disable UART controls until a new read succeeds. SNL shows only the last sent value.

The connection report stays in memory. It contains service IDs, channel properties and commands, omitting raw device addresses. Review it before sharing. The app has no internet permission.

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Open the directory containing settings.gradle in Android Studio or use the Gradle wrapper. The first Gradle build downloads dependencies. There are no external app runtime dependencies.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use gradlew.bat. A standalone build for Bash with zip and the Android SDK is also available. Set ANDROID_HOME and run `bash scripts/build-local.sh`. This builds and verifies `build/LumaCue.apk`. Its test key is generated in the ignored build directory. No signing key is included. Your own build needs its own key and may require uninstalling an existing build signed with a different certificate.

Run `sh tests/run.sh` with a JDK. The suites cover sample frames, split notifications, malformed input, reply checks, timeouts, rapid slider changes, fades, cancellation, send-only levels and simulated Android GATT operations. They run without a radio or physical light.

See [NOTICE.md](NOTICE.md) for protocol references and attribution.
