# Aurelia Study

A calm, offline-first Android study organizer for planning study, organizing materials, and making steady progress toward exams and personal goals.

> **Status:** The Gradle project, theme system, navigation shell, workspace/SAF layer and Room cache are scaffolded. Profiles, library with copy-only import, the PDF annotation spike (view, highlight, pen, sticky notes, sidecar readback), and the Today vertical slice (deadlines with countdown, suggested next action, focus timer with saved sessions, daily check-in) are implemented; other feature screens are still placeholders. **No APK build is available** yet — a build will only be announced after an actual successful build.

## What it aims to do

- **Today dashboard** — nearest deadline with an honest countdown, upcoming work, a suggested next action, focus timer, and daily check-in.
- **Subjects, folders, tags, and resources** — flexible organization that reflects different courses and study habits.
- **Workspace-based resource library** — the student connects a folder of their choice; imported documents are *copied* into it, never moved or altered.
- **Exams, fixed dates, and finish-within goals** — milestones, progress counters, remaining days, and supportive pace estimates.
- **Calendar** — fixed dates, exams, deadlines, and goal target dates in one view.
- **Focus timer** — customizable Pomodoro-style sessions with start/pause/reset and session history.
- **Daily check-ins** — exactly four neutral choices: Full, Medium, Low, F-tier. A blank day stays blank; it is never treated as a zero or a failure.
- **Weekly summaries** — check-in distribution, missed days shown separately, focus time, subject progress, and a practical next step.
- **Flashcards and review queue** — ratings of Again, Hard, Good, and Easy, saved locally.
- **PDF viewing and annotation** — highlights, pen ink, sticky notes, and page notes, with honest disclosure of what is and is not supported.

The app is designed to encourage action without guilt, punishment, or shaming language.

## Storage model

Rather than keeping files in app-private storage, each **user-defined profile** is connected to a folder chosen through Android's Storage Access Framework. That folder holds the imported PDFs plus JSON sidecar files containing metadata and annotations, making the whole workspace portable: copying the folder *is* the backup, and it survives app uninstall. A local Room database acts only as a rebuildable cache for fast queries.

Full details are in [ARCHITECTURE.md](ARCHITECTURE.md). The original product brief is in [Study_Organizer_-_Product_Plan..txt](Study_Organizer_-_Product_Plan..txt).

## Technology

- Kotlin, Jetpack Compose, Material 3
- Coroutines and Flow
- Room (derived cache) and kotlinx.serialization (workspace sidecars)
- Android Storage Access Framework for per-profile folders
- Android `PdfRenderer` with a Compose Canvas annotation layer
- Koin for dependency injection
- Gradle Kotlin DSL with a version catalog

## Repository layout

```
.
├── README.md                              # this file
├── ARCHITECTURE.md                        # full technical architecture
├── THEMES.md                              # the ten built-in palettes and their sources
├── Study_Organizer_-_Product_Plan..txt    # product brief
├── gradle/                                # Gradle wrapper and version catalog
└── app/src/main/java/com/aurelia/study/
    ├── theme/                             # ten palettes, DataStore, theme composable
    ├── ui/                                # navigation, settings and theme picker
    ├── domain/model/                      # serialisable workspace models
    ├── data/workspace/                    # SAF folder access and safe file writes
    └── data/cache/                        # Room cache
```

Feature screens are intentionally placeholders until their implementations land.

## Building

Open the project in Android Studio (or use the bundled Gradle wrapper) and run:

```bash
./gradlew assembleRelease
```

The signed APK will be available under `app/build/outputs/apk/release/`. Until that build succeeds, no APK should be considered available.

## Privacy

Offline only. No account, no login, no analytics, no network calls. Study data stays in the folder the student chooses. The app requests only scoped document-picker access and never asks for broad external-storage permission.
