# Known limitations and verification status

## Not verified in the build environment (no Android SDK, no internet, no device)
- **Nothing was compiled.** The Kotlin/Gradle changes were written and statically reviewed only (bracket/import checks). Expect to fix compile errors on the first CI run. Dependency versions `room 2.8.4`, `pdfbox-android 2.0.27.0`, datastore-preferences were chosen from memory and not resolved.
- Unit tests (`QuizParserTest`, `CompatAndPromptTest`) are written but **were not run**.
- No download, model loading, generation, PDF export, notification, speech or UI behaviour has been run on a device or emulator.
- GitHub push, Actions run and APK release were **not performed**; no APK exists yet.

## Design limitations
- **Premium is a preview.** No billing provider; purchase/restore buttons are disabled; entitlement is always "free" (`EntitlementRepository`). Prices ৳99/৳699 are proposed display values. Premium-only features listed are planned, not built.
- **No manual pause** for downloads: the underlying manager supports cancel (discards partial files) and resume of interrupted downloads.
- Chat re-sends recent turns (≤ ~3,500 chars) as text each turn; long conversations lose older context.
- Quiz/flashcard parsing depends on the small model following a text format; unparseable output is rejected with an error, never faked.
- PDF: text layer only (Apache PDFBox port); scanned PDFs give an error (no OCR). Long PDFs are processed one ~5,000-character part at a time; Q&A picks relevant parts by keyword overlap (no embeddings).
- Voice: uses the system recognizer and TTS (no pause, only stop); may use network depending on device; Bangla needs installed voices.
- Reminders use WorkManager (can be delayed by battery optimisation); exact alarms are not used.
- Only one theme (dark). Database has no migrations yet (version 1); future schema changes must add them.
- Model catalogue is fetched from the public upstream allowlist host (first run needs internet). "Advanced" in Model Center opens the original model tools (custom import, agent skills, etc.); these retain upstream behaviour including its own network features.
- Firebase analytics is disabled by manifest flags; Firebase libraries remain on the classpath (no `google-services.json`).
- The Kotlin source package for the inherited code remains `com.google.ai.edge.gallery` (namespace only, to avoid risky mass refactoring); the installed application ID is `com.nexvora.aischolar`. The legal NOTICE keeps required attribution.
- Hugging Face OAuth redirect scheme placeholder must be set for gated models.
