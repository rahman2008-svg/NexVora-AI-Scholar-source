# Feature implementation report (code written; NOT yet compiled or run)

| Area | Status | Where |
|---|---|---|
| Rebrand (name, appId, strings, icon, splash colours, deep links) | Written | manifest, strings.xml, drawable/icon.xml |
| Design system, splash, onboarding, nav | Written | ui/theme, ui/ScholarApp.kt, screens/Onboarding.kt |
| Home dashboard (streak, minutes, tasks, tools, recents, banner) | Written | screens/HomeScreen.kt |
| AI Study Chat | Written (uses original LiteRT-LM helper) | ChatScreen.kt, ai/TutorEngine.kt |
| Topic Explanation, Q&A, exam questions | Written | ToolScreens.kt |
| Smart Notes + PDF export | Written (PdfDocument API) | ToolScreens.kt, util/PdfExporter.kt |
| Revision: flashcards, MCQ/TF/short quizzes, history | Written | RevisionScreen.kt, ai/QuizParser.kt |
| Study Planner, subjects, exams, reminders | Written | PlannerScreen.kt, util/Reminders.kt |
| Model Center (uses original download manager and gates) | Written | ModelCenterScreen.kt |
| PDF assistant | Written | MoreScreens.kt, util/PdfTextExtractor.kt |
| Image questions | Written, disabled without vision model | MoreScreens.kt |
| Voice learning | Written | Common.kt, MoreScreens.kt |
| Premium preview | Written, purchases unavailable | MoreScreens.kt, data/ScholarPrefs.kt |
| Library, Settings, About, Legal, Privacy | Written | MoreScreens.kt, SettingsScreens.kt |
| Room DB (11 tables) + DataStore | Written | data/ |
| CI workflow | Written | .github/workflows/build_android.yaml |
| Unit tests | Written, not run | app/src/test |
