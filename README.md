# QREATE Bike Connect

Android starter project for investigating the BLE connection advertised by the Qreate City Air / Bigstone C310 display as `DL_8FDFA7`.

## Current prototype
- Requests Android Bluetooth permissions.
- Scans for the exact advertised BLE name `DL_8FDFA7`.
- Connects to the matching device.
- Discovers and displays GATT service and characteristic UUIDs and their advertised properties (READ / WRITE / NOTIFY / INDICATE).

## Important limitations
This is a protocol-discovery prototype, not a finished e-bike dashboard. It does **not** yet decode battery, speed, range, assist level, or trip data. It does not record GPS or trip history and does not implement anti-theft features. It deliberately sends no undocumented writes or motor-control commands.

The exact controller and BLE protocol still need to be identified. Characteristic properties alone do not tell us the meaning or byte format of the data. Capture the discovered UUID list from a real bike before implementing decoding.

## Build
Open this repository in Android Studio (JDK 17; Android SDK 35), sync Gradle, then build the debug APK.

Package: `com.qreate.bikeconnect`
Minimum Android: 8.0 (API 26)
