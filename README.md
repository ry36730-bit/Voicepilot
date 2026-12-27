# VoicePilot — Personal Voice-Command Android App

VoicePilot lets you control and automate your Android smartphone with voice commands in **English (IN/US)** and **Hindi / Hinglish**, using official Android APIs (`SpeechRecognizer`, `Intent` launchers, `CameraManager`, `AudioManager`, `AccessibilityService`, foreground overlay bubble, and home screen widget).

## Included Voice Skills
1. **App Launcher (`AppLauncherSkill`)**: Open any installed app by fuzzy name match (`"open YouTube"`, `"WhatsApp kholo"`, `"launch Camera"`).
2. **Screen Control (`AccessibilityControlSkill`)**: `"back"`, `"home"`, `"recents"`, `"notifications"`, `"quick settings"`, `"lock screen"`, `"screenshot"`, `"split screen"`, `"scroll down / up / left / right"`, `"tap Send"`, `"type hello world"`.
3. **Device Control (`DeviceControlSkill`)**: `"flashlight on / off"`, `"volume 50%"`, `"mute / unmute"`, `"brightness 70%"`, `"Wi-Fi"`, `"Bluetooth"`, `"Hotspot"`, `"Airplane mode"`, `"set alarm 7 am"`, `"set timer 5 minutes"`, `"take a photo"`, `"record video"`.
4. **Calls & Messages (`CommunicationSkill`)**: `"call Mom"`, `"dial 9876543210"`, `"Mom ko call karo"`, `"whatsapp Rahul saying I am coming"`, `"text Mom saying reached home"`.
5. **Media & Web (`MediaWebSkill`)**: `"play / pause"`, `"next song"`, `"previous song"`, `"search YouTube for lo-fi"`, `"navigate to airport"`, `"google weather"`.
6. **Routines (`MacroSkill`)**: `"good morning"`, `"night mode"`, `"driving mode"`, `"focus mode"`.

## Trigger Styles Included
- **Main App Mic Button** + manual text command tester
- **Floating Mic Bubble** (draggable over any app via `SYSTEM_ALERT_WINDOW`)
- **Persistent Notification** with **Listen** and **Stop** quick actions
- **Home Screen Widget** (`VoicePilot Mic`)

## How to Build the APK

### Option 1: Free Cloud Build via GitHub Actions (No Android Studio needed)
1. Create a new GitHub repository and push this entire folder to `main`.
2. Go to the **Actions** tab on GitHub — the **Build VoicePilot Debug APK** workflow runs automatically (from `.github/workflows/build-apk.yml`).
3. Download the **`VoicePilot-debug-apk`** artifact zip, extract `app-debug.apk`, copy it to your phone, and install it.

### Option 2: Local Build in Android Studio
1. Open this folder in **Android Studio**.
2. Wait for Gradle Sync to complete.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## First-Time Setup on Your Phone
Open **VoicePilot** and tap each setup button:
1. **Allow Microphone, Contacts, Phone & Notifications** when prompted.
2. **Enable Screen Control (Accessibility)** → turn on **VoicePilot Screen Control**.
3. **Allow Floating Mic Over Apps** → grant *Display over other apps*, then tap **Start Floating Mic Bubble**.
4. **Allow Brightness Control** → grant *Modify system settings*.
