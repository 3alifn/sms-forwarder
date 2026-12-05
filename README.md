# SMS Forwarder — Android App

📱 Android app that automatically forwards incoming SMS to a webhook URL in real-time.

## ⬇️ Download APK

👉 **[Download Latest APK (Sms-Forwarder.apk)](https://github.com/3alifn/sms-forwarder/releases/latest)**

*(Direct APK file — install on your Android phone)*

---

## ✨ Features

- 📨 **Real-time SMS forwarding** — incoming SMS instantly POSTs to webhook
- 🔄 **Retry system** — failed forwards retry every 10 seconds (3 attempts)
- 📋 **Log history** — view SMS read/forward status (🟢 success / 🔴 failed)
- 📝 **Manual OTP submit** — type OTP manually and send
- ✅ **BD phone validation** — 11-digit Bangladeshi number (01XXXXXXXXX)
- 🔋 **Battery optimization** — one-tap allow (keeps app alive)
- 📌 **Foreground service** — persistent notification, app stays running
- 🔄 **Auto-start on reboot** — app restarts automatically after phone restart
- 🌐 **Webhook status** — check connection (green/red dot)
- 🔒 **Read-only phone** — saved number can't be changed without "Change" button

## 📥 Installation

1. Download the APK from the **[Releases page](https://github.com/3alifn/sms-forwarder/releases/latest)**
2. Open the APK → **Install anyway** (Play Protect warning is normal for sideloaded apps)
3. If blocked: Play Store → Profile → Play Protect → Settings → **Scan apps OFF** → install → re-enable
4. **Allow restricted settings** (Android 13+): Settings → Apps → SMS Forwarder → ⋮ → Allow restricted settings
5. Grant **SMS** permission

## ⚙️ Setup

1. Open the app
2. Enter **Phone number** (11-digit BD: `01XXXXXXXXX`) → Save
3. Allow SMS + Notification permissions
4. Done! SMS will auto-forward to the webhook

## 🔧 Permissions Needed

- **SMS** (RECEIVE_SMS) — read incoming SMS
- **Notification** — foreground service notification
- **Battery optimization** — keep app alive in background
- **Boot** (RECEIVE_BOOT_COMPLETED) — auto-start on phone restart

## 📤 Webhook Format

```
POST https://otp.3tunnel.stream/sms/<TOKEN>
Content-Type: text/plain

Body: ACCT:<phone> | <SMS text>
```

The token is baked into the app build — users never see or need it.

## 🛠️ Build from Source

The APK is auto-built via GitHub Actions on every push and uploaded to Releases.

To build locally:
```bash
./gradlew assembleDebug
```

Requirements: JDK 17, Android SDK (API 34), Gradle 8.7

## 📄 License

MIT License — free to use and modify.
