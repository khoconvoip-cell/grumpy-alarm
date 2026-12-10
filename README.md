# Grumpy Alarm 😑⏰

An alarm clock that roasts you. Built for Android 8.0+ (API 26).

## What makes it funny

| Feature | What it does |
|---|---|
| **3 personalities** | 😌 Beast Mode (patronising), 😏 Passive-Aggressive (the default, the mean one), 🦱 Drill Sergeant (ALL CAPS) |
| **Hold-to-dismiss** | 3 full seconds of holding a button. Let go and it resets. The ring taunts you as it fills. |
| **Dodging snooze** | The snooze button physically runs away the first two times you tap it. Third tap actually snoozes 5 min. |
| **Rotating taunts** | A new line every 6 seconds while it rings. "I could do this all day. I literally run on a battery." |
| **Back button immunity** | Pressing back does not escape. It just insults you. |
| **Procedural audio** | No audio files. Each personality synthesises its own tone live (chime / digital bee-bee-beep / siren). |

## Install (no build needed)

Grab the APK from [Releases](https://github.com/khoconvoip-cell/grumpy-alarm/releases/latest), open it on your phone, allow "install from unknown sources", done.

It's debug-signed — fine for sideloading, **not** for Play Store upload. Android 8.0+ (API 26).

## Build

```bash
export JAVA_HOME=/path/to/jdk17
./gradlew assembleDebug
```
APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Notes

- Tones are generated with `AudioTrack` at 44.1 kHz — no assets, APK stays tiny.
- Alarms survive reboot (`BootReceiver`).
- On Android 12+ the app warns if exact alarms are blocked; it falls back to inexact alarms so they still fire, just possibly a minute late.
