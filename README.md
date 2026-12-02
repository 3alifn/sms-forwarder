# IVAC SMS Forwarder — Android App

IVAC_BD এর SMS পেলে webhook এ POST করে (auto OTP forwarding)।

## কী করে:
- Phone number সেভ (user input)
- Webhook URL pre-bind: `https://otp.3tunnel.stream/sms`
- IVAC_BD filter (message এ "IVACBD" থাকলে)
- SMS পেলে POST: `ACCT:<phone> | <full SMS text>`

## Build (Android Studio):
1. Android Studio install (https://developer.android.com/studio)
2. File → Open → এই `SmsForwarder` ফোল্ডার সিলেক্ট
3. Gradle sync শেষ হওয়া পর্যন্ত অপেক্ষা করুন
4. Build → Build APK(s)
5. APK পাবেন: `app/build/outputs/apk/debug/app-debug.apk`
6. ফোনে install করুন (Settings → Allow unknown sources)

## ফোনে setup:
1. App খুলুন
2. Phone number লিখুন → Save
3. SMS permission allow করুন
4. Done! IVAC_BD SMS এলে auto POST হবে

## Webhook (যেকোনো একটা):
- Production: https://otp.3tunnel.stream/sms
- Local LAN:  http://100.81.118.94:5000/sms
