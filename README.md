# Quest Control Center + Voice Studio

Standalone Android utility for Meta Quest 3S and Quest 3.

## Voice Studio prototype
- Local microphone monitor with Normal, Deep, High, Robot, Radio, and Echo processing.
- Import and play a custom audio file.
- Built-in test beep.
- Microphone permission is requested only when starting the monitor.

## Important platform limitation
Quest does not expose a supported system-wide virtual microphone API to ordinary sideloaded apps. Voice Studio currently processes and plays audio locally while its screen is active; it does **not** inject processed microphone audio or soundboard audio into other games. A game must provide an approved voice-chat integration or audio-input route for other players to hear it. Background microphone operation is also not promised by this prototype.

## Existing Quest Control Center features
- Device dashboard: model, Android version, battery percentage, and available storage.
- Installed app list and launch buttons.
- Local game profiles.
- Performance capability information and Android settings shortcuts.
- Wireless ADB pairing utilities already present in the project.

## Build
GitHub Actions builds a debug APK on pushes to `main` and can also be run manually.

Open **Actions** → **Build Quest Control Center APK** → latest run → **Artifacts** → `Quest-Control-Center-debug`.

The output is a debug APK for testing, not a Play Store release.
