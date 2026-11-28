<!-- Aero logo: custom SourajitVFX edition -->
<p align="center">
  <img src="assets/aero-sourajitvfx.svg" alt="Aero by SourajitVFX" width="220">
</p>

<h1 align="center">AERO · SOURAJITVFX EDITION</h1>

<p align="center">
  <b>Your real-time, voice-to-voice AI assistant for Android.</b><br>
  Bol — aur Aero karega. Kaan par baat, screen pe control, aur yaad bhi rakhega.
</p>

<p align="center">
  <b>Customized fork maintained by SourajitVFX</b> · Original upstream project by Kartik Sharma (SparkedIX)
</p>

---

## 📥 Download

This is a public fork of the original Aero project. Check the
[Releases](https://github.com/Rdx690/Aero/releases) page for builds published
in this fork. If no release is listed, build the APK locally using the steps below.

- First run: onboarding asks for a **free Google AI Studio API key**
  (https://aistudio.google.com/app/apikey), tests it, then asks your name/hobbies.

---

## ✨ Introduction

**Aero** is a native Android voice assistant that talks back — not just texts.
It uses the **Gemini Live API** (bidirectional WebSocket audio streaming), so the
conversation is a real-time, natural voice call. You can speak, interrupt, ask
follow-ups, and get spoken answers in **Hindi / Hinglish / English**.

All core intelligence runs on-device + in the live model session; the app needs
**no server** of its own for day-to-day use.

### SourajitVFX personalization

- Assistant name: **Aero**
- Primary user's name: **Sourajit**
- User / creator handle: **SourajitVFX**
- Ask Aero: `Mera naam kya hai?` → Aero answers **Sourajit**.
- Ask Aero: `Mera username kya hai?` → Aero answers **SourajitVFX**.
- Say `Yaad rakho ...` to save additional personal facts on this phone.

---

## ⚡ Features

### 🗣️ Conversation
- Voice-to-voice, real-time replies (no waiting for full text).
- Interrupt anytime — just start speaking.
- Replies in Hindi / Hinglish / English.
- Background internet searches (non-blocking): the app searches in the
  background and Aero announces results naturally mid-conversation.

### 🧠 Memory (on-device, no server)
- `"Yaad rakho mera naam Sourajit hai"` → saved on this phone and injected into future sessions.
- `"Tujhe kya yaad hai"` → Aero tells you what it remembers.
- `"Bhool jao …"` → removes memories.

### ⏰ Reminders & Calls (call-style UI)
- `"Kal shaam 5 baje yaad karao"` → at that time the phone **rings like a real call**.
- Full-screen incoming-call UI → Answer / Decline; in-call screen with
  **speaker/earpiece toggle**, mute, timer, end call, and voice-set reminders.
- Manage existing reminders: list / cancel / delay / earlier / fire now / clear all.

### 📱 Phone & App Control
- Open / close apps, clear recents, go home, back, scroll, click, type.
- Real SIM calls, WhatsApp messages / voice / video calls.
- Torch, Bluetooth, brightness, volume, screenshot, WiFi/data settings.
- Front/back camera live view; screen share for "screen par kya hai?" questions.

### 🤖 Autonomous Screen Agent
- `"Agent chalao — Instagram kholo aur search karo"` → Aero sees the screen
  (2-second in-memory feed — **nothing is saved to storage**), plans steps with
  the model, and taps/types/navigates by itself until the goal is done.

### 📩 WhatsApp Auto-Reply
- `"Auto-reply on"` → when you're busy, Aero answers WhatsApp messages itself
  (AI-generated replies) using the notification quick-reply path — the full
  WhatsApp app doesn't open.
- Limit to specific contacts: `"Auto-reply sirf Riya ke liye"`.

### 🩺 Device Health
- `"Battery batao"` → level, charging state, temperature.
- `"Device status"` → battery + storage free + RAM free + uptime + model.

### 🎨 Experience
- Floating orb overlay — available on any screen.
- Onboarding: typing welcome → API key test → name/hobbies.
- Mute & screen-share controls with clear red states; adjustable voices/moods.

---

## 🔒 Security & Privacy

- **API key** stored in app-private storage — never uploaded anywhere.
- **Memory & reminders** in app-local storage — no server, no cloud.
- **Microphone** used only while a session is active — no background hotword.
- **Screen feed** lives only in memory (latest frame), never written to disk,
  and is active only while the agent/screen-share needs it.
- **Permissions** are requested when a feature needs them; all are user-controlled.

---

## 🤝 Support & Credits

- **Fork maintainer / customization:** SourajitVFX
- **Fork repository:** [Rdx690/Aero](https://github.com/Rdx690/Aero)
- **Original upstream project:** [SPARKEDIX/Aero](https://github.com/SPARKEDIX/Aero)
- **Original creator:** Kartik Sharma (SparkedIX)
- Preserve the upstream project's AGPL-3.0 license and attribution notices.

---

## 🛠️ Build

```
./gradlew assembleRelease
```

APK output: `app/build/outputs/apk/release/app-release.apk`

---

<p align="center">
  Customized with ❤️ by <b>SourajitVFX</b><br>
  Based on the original Aero project by Kartik Sharma (SparkedIX)
</p>


## 💬 Aero Chat — AI + Community

Aero now includes a dedicated Chat screen with two modes:

- **AI Chat:** text conversations through the Gemini `gemini-2.5-flash` API using the API key already stored in Aero Settings. The latest conversation turns are stored locally on the phone.
- **Community:** a shared authenticated room for Aero users, backed by Supabase. Messages are polled every five seconds.

### Enable Community Chat
1. Create a free project at https://supabase.com.
2. Run [supabase/aero_chat.sql](supabase/aero_chat.sql) in the Supabase SQL Editor.
3. Copy the Project URL and anon/publishable key from Project Settings → API.
4. Open Aero → Chat → Community. Save the Project URL and anon key, then Sign Up or Log In.
5. If email confirmation is enabled, confirm your email before logging in.

**Security:** Never put a Supabase service-role key in the Android app. The SQL uses Row Level Security so authenticated users can read the shared room and insert messages only as their own account. Community chat is a shared room, not private one-to-one messaging. It currently refreshes by polling rather than a realtime socket.
