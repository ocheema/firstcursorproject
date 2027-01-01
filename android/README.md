# JoinQueue Notifier (Android)

Personal sideload app. Opens the Feather campaign **inside the app** and clicks **Join Queue** with JavaScript on an adjustable interval (default 10s, **±3s** randomization, min 1s). Only notifies on successful join.

## v1.5 — Daily auto-start

- Toggle **Daily auto-start** (default on)
- Pick a local time (default **05:00**)
- Uses `AlarmManager.setAlarmClock`, re-armed after each fire, reboot, and app update
- Next scheduled start is shown in the UI

### Permissions to allow on the phone

1. **Notifications** — so success / auto-start-failure alerts show  
2. **Exact alarms** — tap **Allow exact alarms** in the app (Android 12+)  
3. **Battery exemption** — tap **Battery exemption** so Doze does not delay the 5:00 AM start  
4. Stay **logged into Feather** in the in-app browser at least once (cookies persist)

If auto-start cannot begin (exact alarms denied, UI cannot open, page not ready), you get a notification: “Auto-start couldn't begin”.

## Download APK

https://github.com/ocheema/firstcursorproject/raw/cursor/joinqueue-notifier-e788/android/dist/JoinQueueNotifier-debug.apk

Uninstall older versions first if the update is blocked, then install.

## How to use

1. Open the app and log into Feather on that screen  
2. Set **Interval (sec)** if you want (each wait is base ±3s)  
3. Leave **Daily auto-start** on and confirm the time / next start  
4. Grant exact alarms + battery exemption  
5. Or tap **Start** manually and leave the app open  

## Build

```bash
cd android
# local.properties: sdk.dir=/path/to/Android/Sdk
./gradlew testDebugUnitTest assembleDebug
```
