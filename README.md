# JoinQueue Notifier

Clicks **Join Queue** on a Feather campaign page every ~10 seconds (±3 seconds) and notifies you only when a join actually succeeds.

## Android (runs fully on your phone)

In-app browser + JavaScript clicker with **daily auto-start** (default 05:00 local).

**Download APK:**  
https://github.com/ocheema/firstcursorproject/raw/cursor/joinqueue-notifier-e788/android/dist/JoinQueueNotifier-debug.apk

1. Install the APK  
2. Log into Feather in the app once  
3. Allow **exact alarms** and **battery exemption**  
4. Leave daily auto-start on (or tap **Start** manually)

Details: [`android/README.md`](android/README.md)

## Desktop (Node + Playwright)

```bash
npm install
cp .env.example .env
npm start
```
