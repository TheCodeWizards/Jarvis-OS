# Jarvis-OS (Personal AI Voice & Full-Device Control Assistant)

Jarvis-OS is a native Kotlin Android application (Min SDK 26, Target SDK 35) built for personal sideloading, combining **Google Gemini 2.5 Flash Function Calling (Free Tier)**, **English & Hindi/Hinglish Speech Recognition**, **Text-to-Speech feedback**, **Floating Overlay HUD**, and an **AccessibilityService UI Automation Engine**.

## Core Capabilities

1. **Voice & Text Command Interface**
   - Native Android `SpeechRecognizer` supporting `en-IN`, `hi-IN` (Hindi/Hinglish), and `en-US` with live partial transcripts and animated RMS orb.
   - `TextToSpeech` spoken confirmations in English or Hindi.
   - Draggable floating HUD bubble (`FloatingAssistantService`) accessible over any app.

2. **Gemini 2.5 Flash Brain + Offline Fallback**
   - Uses `gemini-2.5-flash` REST `generateContent` with **14 function-calling tools**.
   - Automatic deterministic **Offline Command Parser** (Regex/Intent router) when offline or before an API key is configured.

3. **Full Phone Action Engine & Accessibility Automation**
   - **Direct Phone Calls:** `ContactsContract` lookup + `Intent.ACTION_CALL`.
   - **YouTube & Web Search:** Search YouTube and auto-play top video results, or run Google searches.
   - **App Launcher & System Panels:** Launch any installed app by name/package, open Wi-Fi, Bluetooth, Volume, Display settings, set alarms/timers.
   - **UI Automation (`DeviceControlAccessibilityService`):** Read active window hierarchy, click buttons by text/description/view-id (auto-install on Play Store, auto-send on WhatsApp), type into input fields, scroll, and perform global navigation actions.

4. **Sideload Permissions & Android 13+ Helper**
   - Interactive Setup checklist for `RECORD_AUDIO`, `CALL_PHONE`, `READ_CONTACTS`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, and `AccessibilityService`.
   - One-tap **App Info** shortcut to enable **"Allow restricted settings"** on Android 13+ before enabling Accessibility.

## Setup & Free Gemini API Key

1. Get a free API key from [Google AI Studio](https://aistudio.google.com/apikey).
2. Either:
   - Paste it directly inside the app's **Settings** tab on your phone (no rebuild needed), **or**
   - Copy `local.properties.example` to `local.properties` and set `GEMINI_API_KEY=your_key_here` before building.

## Build Debug APK

```bash
./gradlew assembleDebug
```

Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`
