# NexVora AI Scholar — Your Personal AI Tutor

Native Android study app that runs a language model **on your phone**. Ask questions, get explanations, make notes, practise with quizzes and flashcards, plan your study time and work with your own PDFs — in Bangla or English.

- **Developer:** Prince AR Abdur Rahman
- **Publisher:** NexVora Lab's Ofc
- **Version:** 1.0.0 · **Package:** `com.nexvora.aischolar` · **Min Android:** 12 (API 31)
- © 2026 NexVora Lab's Ofc. All Rights Reserved. See [NOTICE](NOTICE) for open-source attribution.

## Features (what is actually implemented)
AI Study Chat (modes, history, rename/delete, copy/share, regenerate, stop, Markdown) · Topic Explanation · Smart Notes (Room, search, favourites, real PDF export) · Question Answering + exam questions · Revision (flashcards, MCQ / True-False / short-answer quizzes, wrong-answer review, history) · Study Planner (daily/weekly/monthly, subjects, exams, reminders) · Model Center (real downloads) · PDF assistant (text PDFs) · Image questions (vision-capable models only) · Voice input / read-aloud (device speech services) · Library · Settings · Premium **preview** (no purchases).
See [docs/FEATURE_REPORT.md](docs/FEATURE_REPORT.md) and [docs/KNOWN_LIMITATIONS.md](docs/KNOWN_LIMITATIONS.md) for exact status — nothing is claimed as tested unless it was.

## Install
1. Build with GitHub Actions (below) or locally, then install `NexVora-AI-Scholar.apk` (enable “install unknown apps”).
2. Open **Models**, download a model that fits your phone (check RAM/storage hints), tap **Use**.
3. Start learning. After the model is downloaded, AI features work offline.

## Build
Requirements: JDK 21, Android SDK platform 37.
```bash
cd Android/src
./gradlew testDebugUnitTest
./gradlew assembleDebug      # app/build/outputs/apk/debug/
```
GitHub Actions (`.github/workflows/build_android.yaml`) runs tests, builds the debug APK, uploads it as an artifact and publishes `NexVora-AI-Scholar.apk` as a GitHub Release asset on every push to `main`/`master` and on manual dispatch. The APK is **debug-signed**; a Play Store release needs your own signing key.

## Models
See [docs/MODEL_COMPATIBILITY.md](docs/MODEL_COMPATIBILITY.md). Some models are gated on Hugging Face and need a Hugging Face sign-in configured by the app owner (OAuth redirect scheme in `app/build.gradle.kts`).

## Publish to GitHub
```bash
git init && git add . && git commit -m "NexVora AI Scholar 1.0.0"
git branch -M main
git remote add origin git@github.com:rahman2008-svg/NexVora-AI-Scholar.git
git push -u origin main
```
Release URL after the first successful run: `https://github.com/rahman2008-svg/NexVora-AI-Scholar/releases` (asset `NexVora-AI-Scholar.apk`; the tag is `v1.0.0-build<run number>`).

## Privacy
Everything stays on the device; no account, ads or analytics. See the in-app Privacy screen.
