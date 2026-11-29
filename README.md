# SMS → Gmail (AutoMsgForward)

English | [简体中文](README.zh-CN.md)

An Android app that forwards every text message your phone receives to your Gmail inbox, automatically.

Use it to read one-time codes and bank alerts on your computer, to keep a searchable archive of your texts in Gmail,
or to get the texts from a second SIM or a spare phone you leave at home.

<img src="docs/screenshot.png" alt="SMS → Gmail settings screen" width="300">

## Features

- **Automatic:** forwards each new SMS in the background, even when the app is closed.
- **Reliable:** if the phone is offline, the message waits for a connection and is retried (up to 10 tries, with growing delays).
- **Catches up:** if a text arrives while the app isn't running (for example right after the phone restarts),
  it is picked up from the inbox and forwarded as soon as the app starts again.
- **Survives restarts:** the app starts itself after the phone reboots and keeps running in the background,
  shown by a silent *Forwarding texts to Gmail* notification.
- **Self-healing:** a check every 15 minutes restarts forwarding if the phone killed the app,
  and forwards any texts that arrived while it was down.
- **Complete:** long texts that arrive in several parts are joined back into one email.
- **5G messages / RCS (optional):** messages that aren't SMS, such as 5G消息 and RCS chat, can be forwarded
  from the Messages app's notifications once you allow notification access. Their emails say *Message from* instead of *SMS from*.
- **No duplicates:** a text the system delivers twice is only emailed once.
- **Secure:** your Gmail app password is encrypted with a key held in the Android Keystore. Mail goes over TLS to `smtp.gmail.com`.
- **No servers:** the app talks only to Gmail. There is no backend, account or analytics.

Each email looks like this:

```
Subject: SMS from +15551234: Your verification code is 482913. Do no…

From: +15551234
Received: 2026-11-11 21:48:07 PST
Device: Google Pixel 7

Your verification code is 482913. Do not share it.
```

## Install

1. Download `AutoMsgForward-<version>.apk` from the [latest release](../../releases/latest) on your Android phone (Android 8.0 or newer).
2. Open it. If Android asks, allow your browser or file manager to **install unknown apps**.

> The APK is signed with a debug key and is meant for personal sideloading. It is not on the Play Store:
> Google Play only allows SMS permissions for apps that are the default SMS app.

## Set up

### 1. Create a Gmail app password

The app signs in to Gmail with an **app password**, not your normal password.

1. Turn on [2-Step Verification](https://myaccount.google.com/signinoptions/two-step-verification) for your Google account (app passwords require it).
2. Go to <https://myaccount.google.com/apppasswords>, enter a name such as `SMS forwarder`, and click **Create**.
3. Copy the 16-letter password. Spaces don't matter; the app removes them.

### 2. Configure the app

1. Open **SMS → Gmail** and tap **Grant permission**, then **Allow** each prompt. The app needs SMS access
   (to receive new texts, and to read any it missed from the inbox) and notifications (for the "running" notice).
2. Enter **Your Gmail address** and the **Gmail app password**.
3. *(Optional)* Enter a different **Forward to** address. Leave it blank to send the emails to yourself.
4. Tap **Save**. The form folds into a card showing your account, and **Forwarding** turns on.
5. Tap **Send test email** and check that it arrives (look in Spam too). The card changes to **✓ Connected**.

You're done. The card at the top always shows the account's state:

| Card | Meaning |
| --- | --- |
| **Not set up** | No account saved yet. |
| **Saved, not verified yet** | Saved, but Gmail hasn't accepted a login since. Send a test email. |
| **✓ Connected** | Gmail accepted the last test email or forward. Shows when it was verified. |
| **✕ Gmail rejected the login** | Texts aren't being forwarded. Tap **Change** and enter a new app password. |
| **Forwarding is off** | The **Forwarding** switch is off. |

To use a different account or app password, tap **Change**. Changing either resets the card to *Saved, not verified yet*.
The **Last activity** line at the bottom shows the result of the most recent forward.

**Optional: 5G messages / RCS.** Some messages in the Messages app aren't SMS (for example 5G消息 from
services such as 百度, or RCS chat), and Android never hands them to other apps. To forward them too, tap
**Allow notification access** in the *Also forward 5G messages / RCS* card and turn the app on. The app then
reads the Messages app's notifications and forwards those messages; texts that also arrive as SMS are
still emailed only once. If Android says it's a *restricted setting*, open **App info → ⋮ → Allow restricted
settings** and try again. Only messages that show a notification are forwarded this way.

A silent **Forwarding texts to Gmail** notification stays in the notification shade while forwarding is on.
It keeps the app running so the phone keeps delivering texts to it; you can collapse it, but don't block it.

### 3. Let it run in the background (required on most phones)

Many phones pause or block background apps to save battery. If that happens, texts that arrive while the
screen is locked are **held back and only forwarded when you next open the app**. Do all of these steps:

1. **Allow background running.** In the app, tap **Allow** in the *Allow running in background* card and
   confirm. This removes the app from battery optimization.
2. **Turn on auto launch** (OnePlus, OPPO, realme, Xiaomi, vivo, Huawei, Honor). In the app, tap
   **App settings** (or go to **Settings → Apps → App management → SMS → Gmail**), then:
   - **Battery usage → Allow background activity** → on
   - **Allow auto launch** (自启动) → on
3. **Keep Wi-Fi or mobile data on.** Texts that arrive offline are queued and sent once the phone is back online.
4. **Don't swipe the app away** from the recent apps screen. On these phones that force-stops it.
   To be safe, lock it there: open the recent apps screen, pull down on (or long-press) the app's card, and tap the 🔒.

Then lock the phone, wait a few minutes, and send yourself a text to check that it's forwarded right away.

<details>
<summary>Where these settings are on other phones</summary>

| Phone | Battery | Auto launch |
| --- | --- | --- |
| OnePlus / OPPO / realme (ColorOS, OxygenOS) | App info → Battery usage → **Allow background activity** | App info → Battery usage → **Allow auto launch** |
| Xiaomi / Redmi / POCO (MIUI, HyperOS) | App info → Battery saver → **No restrictions** | App info → **Autostart** |
| vivo / iQOO (OriginOS, Funtouch) | Settings → Battery → Background power consumption → **Allow** | i Manager → App manager → **Auto start** |
| Huawei / Honor (EMUI, MagicOS) | Settings → Battery → App launch → turn off **Manage automatically**, then turn on all three switches | (included in the same screen) |
| Samsung (One UI) | App info → Battery → **Unrestricted** | not needed |
| Pixel and other stock Android | App info → App battery usage → **Unrestricted** | not needed |

Menu names change between versions; if you can't find one, search Settings for "auto launch", "autostart" or "background".
The site <https://dontkillmyapp.com> has detailed, per-model instructions.
</details>

**Why this is needed:** on a OnePlus 13 (ColorOS 16), the system log showed ColorOS freezing the app about
10 seconds after the screen turned off, and its auto-launch manager refusing to deliver new texts to the app
(`OplusAppStartupManager: prevent start … SMS_RECEIVED`). The texts were only delivered once the app was
opened. Apps can't grant themselves these exemptions, so they have to be turned on in Settings.

A second test found that ColorOS only delivers a text to the app if the app's process is already running
(`OplusAppStartupManager: skip broadcast for proc does not exist … SMS_RECEIVED`). A frozen process is fine,
but after the phone restarted overnight the process was gone and every text was skipped. The app therefore
starts itself after a reboot, keeps a foreground service running, and reads the inbox for anything it missed.
After a reboot ColorOS still delays the app's start by a few minutes; texts that arrive during that window
are forwarded by the inbox catch-up once the app starts.

## Troubleshooting

| What you see | What to do |
| --- | --- |
| Red card: "Gmail rejected the login" | Tap **Change**, check the address, and enter a new app password. 2-Step Verification must be on. |
| Card stays on "Saved, not verified yet" | Tap **Send test email**. If it fails with a network error, check the internet connection and try again. |
| **Send test email** or **Save** is greyed out | The Gmail address, app password or "Forward to" address is missing or invalid. **Save** also stays grey until you change something. |
| Test works but texts aren't forwarded | Check that the **Forwarding** switch is on and the SMS permission is granted. |
| Status says "Queued … sends when the phone is online" | The phone has no internet. Turn on Wi-Fi or mobile data; the queued texts are sent automatically. |
| Texts are only forwarded when I open the app, or when the screen is on | The phone is pausing the app in the background. Follow every step in [Let it run in the background](#3-let-it-run-in-the-background-required-on-most-phones), especially **Auto launch**, and don't swipe the app away. |
| Status says "Retrying" | The phone has no internet, or Gmail is unreachable. It will retry on its own. |
| Some messages never arrive | They're probably 5G messages or RCS chat, which aren't SMS. Allow notification access (see *Optional: 5G messages / RCS* above). |

To stop forwarding, turn off the **Forwarding** switch, or uninstall the app.
If you no longer use the app, also revoke its app password at <https://myaccount.google.com/apppasswords>.

## Limits

- After the phone restarts, Android holds all incoming texts until you unlock it for the first time.
  They are forwarded shortly after you unlock (on ColorOS, within a few minutes).
- The inbox catch-up only sees texts your messaging app saves to the standard SMS inbox. Some messaging
  apps hide or auto-delete one-time verification codes; if one of those arrives while the app isn't running,
  it can't be recovered.
- When you first grant SMS access, only texts that arrive from then on are forwarded, not your old messages.
- Very long texts are cut off at 2,500 characters.
- MMS (pictures) are not forwarded. 5G messages and RCS chat are forwarded only with notification access,
  and only their text as shown in the notification. Messages that arrive silently, or whose notification is
  turned off or shows only "1 new message", can't be read. Messages from before you allowed notification
  access aren't forwarded. Some phones on Android 15+ hide notifications that contain a verification code
  from other apps, so 5G-message verification codes can't be forwarded there.

## Build from source

You need JDK 17 or newer and the Android SDK (Android Studio is the easiest way to get both).

```bash
./gradlew testDebugUnitTest   # run unit tests
./gradlew assembleDebug       # build app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # install on a connected device or emulator
```

### Testing on an emulator

Send a fake text to a running emulator:

```bash
adb emu sms send 5551234 "Your verification code is 482913"
```

Or use the emulator's **⋯ → Phone → Send message**.

If clicking a text field shows a small floating toolbar instead of the keyboard, the emulator is treating your
mouse as a stylus and Android has opened handwriting mode. Turn it off with:

```bash
adb shell settings put secure stylus_handwriting_enabled 0
```

## How it works

```
SMS_RECEIVED broadcast ──► SmsReceiver ──► ForwardWorker (WorkManager) ──► GmailSender ──► smtp.gmail.com:587
                          joins parts      waits for network, retries      STARTTLS + app password
```

| File | Role |
| --- | --- |
| `sms/SmsReceiver.kt` | Receives the system broadcast and joins multipart messages |
| `sms/InboxCatchUp.kt`, `sms/CatchUp.kt` | On every app start, forwards inbox texts that arrived while the app wasn't running |
| `service/KeepAliveService.kt` | Foreground service that keeps the process alive so ROMs keep delivering texts |
| `service/BootReceiver.kt` | Starts the service after a reboot or an app update |
| `service/WatchdogWorker.kt` | Every 15 minutes, restarts the service if it was killed and catches up on missed texts |
| `mail/ForwardWorker.kt` | Background job: builds the email, sends it, retries on failure |
| `mail/GmailSender.kt` | SMTP client (JavaMail for Android) |
| `mail/EmailContent.kt` | Formats the subject and body |
| `notify/MessageNotificationListener.kt` | Reads the Messages app's notifications to forward 5G messages / RCS |
| `notify/MessageMatch.kt` | Recognises a message that arrived both as SMS and as a notification, so it's emailed once |
| `data/SettingsRepository.kt` | Stores settings; the app password is encrypted via `SecretCipher.kt` |
| `data/AccountStatus.kt` | Decides what the account card shows, from the saved account and the last Gmail login result |
| `ui/SettingsScreen.kt` | The settings screen (Jetpack Compose) |
| `ui/AccountCard.kt` | The account status card at the top of the screen |
| `ui/ChatMessagesSection.kt` | The card that asks for notification access |
