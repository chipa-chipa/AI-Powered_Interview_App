# 📱 Field Talks — HiTechSquad Capstone Project 2025

An AI-powered Android application for conducting and analyzing field interviews. Built as a capstone project at RMIT University.

---

## 🔗 Links

- **Admin Panel (live):** [https://hi-tech-squad-admin-page.onrender.com/](https://hi-tech-squad-admin-page.onrender.com/)

---

## 📖 About

Field Talks is a mobile tool designed for researchers and field workers to conduct structured audio interviews on the go. Users select a question set, record answers on their Android device, and submit recordings to the backend — where AI automatically transcribes and analyzes the content.

---

## ✨ Features

- **User Authentication** — Secure login and session management
- **Question Sets** — Guided interview flows with predefined question sets fetched from the server
- **Audio Recording** — In-app microphone recording for each interview question
- **Cloud Storage** — Recordings uploaded to AWS S3
- **AI Transcription** — Audio transcribed via ElevenLabs API
- **AI Analysis** — Gemini 1.5 Flash summarizes transcripts into key points, action items, suggestions, and sentiment
- **Saved Files** — Browse, playback, and manage all past recordings
- **Admin Panel** — Web-based dashboard for managing users, question sets, and submissions

---

## 🛠️ Tech Stack

### Android App
| Technology | Purpose |
|---|---|
| Kotlin | Primary language |
| Jetpack Compose | UI framework |
| Retrofit + OkHttp | REST API communication |
| Android MediaRecorder | Audio capture |
| DataStore | Local user preferences |

### Backend (Node.js)
| Technology | Purpose |
|---|---|
| Express.js | REST API server |
| MongoDB | Database |
| AWS S3 | Audio file storage |
| ElevenLabs API | Speech-to-text transcription |
| Google Gemini 1.5 Flash | AI analysis & summarization |
| Multer | File upload handling |

---

## 🚀 Getting Started

### Clone the repository

```bash
git clone https://github.com/твой_ник/AI-Powered_Interview_App.git
cd AI-Powered_Interview_App
```

### Android App

1. Open the `AI-Powered_Interview_App/AI-Powered_Interview_App` folder in **Android Studio**
2. In `network/RetrofitClient.kt`, set the backend base URL to point to your server
3. Build and run on a physical device or emulator (API 26+)

> The app requires microphone permission (`RECORD_AUDIO`) which is requested at runtime.

### Backend

1. Navigate to `interview-backend/Backend Nodejs/`
2. Install dependencies:
   ```bash
   npm install
   ```
3. Create a `.env` file with the following variables:
   ```env
   AWS_ACCESS_KEY_ID=your_key
   AWS_SECRET_ACCESS_KEY=your_secret
   AWS_REGION=your_region
   ELEVENLABS_API_KEY=your_key
   GEMINI_API_KEY=your_key
   MONGODB_URI=your_mongodb_uri
   ```
4. Start the server:
   ```bash
   npm start
   ```
   The server runs on port `3001` by default.

---

## 📁 Project Structure

```
AI-Powered_Interview_App/
├── AI-Powered_Interview_App/    # Android app (Android Studio project)
│   └── app/src/main/
│       ├── java/com/example/hitechsquadapp/
│       │   ├── MainActivity.kt
│       │   ├── LoginScreen.kt
│       │   ├── DashboardScreen.kt
│       │   ├── RecordingScreen.kt
│       │   ├── SavedFiles.kt
│       │   ├── ViewRecording.kt
│       │   ├── model/           # Data models
│       │   └── network/         # Retrofit API client
│       └── res/                 # Resources & layouts
├── interview-backend/
│   └── Backend Nodejs/
│       ├── index.js             # Express server & all API routes
│       ├── db/mongo.js          # MongoDB connection
│       └── package.json
├── .gitignore
└── README.md
```

---

## 👥 Team

**HiTechSquad** — RMIT University Capstone Project 2025

---

## 📄 License

This project was developed for academic purposes as part of the RMIT University Capstone Program 2025.
