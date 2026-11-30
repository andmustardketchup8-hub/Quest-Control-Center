# Quest Control Center

A standalone Android utility starter project targeting Meta Quest 3S and Quest 3.

## Current features
- Device dashboard: model, Android version, battery percentage, and approximate app-data storage.
- Installed app list and launch buttons.
- Local game profiles (notes saved privately on the headset).
- Performance capability information that clearly explains Android/Meta permission limits.
- Shortcut to Android settings.

## Important limitations
A normal sideloaded Android app cannot change privileged Quest-wide CPU/GPU clocks, system render resolution, refresh-rate overrides, or universal FFR settings. This project does not pretend those protected operations succeeded. It does not root the headset or bypass platform security.

## Build
GitHub Actions builds a debug APK on pushes to the main branch and can also be run manually.

Download the APK from the workflow run's Artifacts section. The output is a debug APK for testing, not a Play Store release.
