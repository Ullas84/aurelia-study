# Aurelia Study Organizer — Architecture

Companion to `Study_Organizer_-_Product_Plan..txt`. This document defines *how* the app is built: storage model, data flow, modules, and the decisions that were made during planning.

---

## 1. Scope

An offline-first, portrait-first Android study organizer. No account, no login, no network dependency. All study data and imported materials are stored in a **folder the student chooses**, organised into **user-defined profiles**. The intended deliverable is an installable APK, and a build is only described as available after a real successful build.

---

## 2. Locked design decisions

| Decision | Choice |
|---|---|
| Runtime | Offline only; no account, no login, no remote services |
| Storage location | Student-chosen workspace folder via Android Storage Access Framework (SAF). **No app-private storage for user files.** |
| Profiles | User-defined, unlimited, no presets. One workspace folder per profile. |
| Source of truth | JSON sidecar files inside the workspace folder |
| Cache | Room (SQLite) in app-private storage, **derived and rebuildable** from sidecars |
| Import behaviour | Copy the selected document into the workspace; never move, delete, overwrite, or alter the original |
| PDF | View with Android `PdfRenderer`; annotate with a Compose `Canvas` overlay; store annotations as sidecar data |
| Annotation tools | Highlight, freehand pen, sticky notes, page-linked notes |
| Deletion | Confirmed, recoverable via a workspace `trash/` folder |
| Backup/restore | Copy the workspace folder; zip export/import offered as convenience |
| Uninstall | Workspace files survive; SAF permission is revoked and must be re-granted after reinstall |
| Stack | Kotlin + Jetpack Compose + Material 3, Gradle Kotlin DSL |

---

## 3. Workspace storage model

### 3.1 Folder selection

Each profile is connected to a folder selected through `ACTION_OPEN_DOCUMENT_TREE`. The app calls `takePersistableUriPermission(...)` with `FLAG_GRANT_READ_URI_PERMISSION | FLAG_GRANT_WRITE_URI_PERMISSION`, so access survives reboots. Android revokes this grant on uninstall; the app must therefore present a **reconnect workspace** flow after reinstall.

The app creates its own subfolder inside the chosen location so it never scatters files into a folder that may contain unrelated material:

```
<student-chosen folder>/Aurelia Study/
  manifest.json                 # file index + mtimes + schema version (cold-start optimisation)
  profile.json                  # profile id, name, settings, colour/theme
  data/
    index.json                  # ALL structured study data for this profile
  files/
    <uuid>.pdf                  # imported PDF copy, immutable
    <uuid>.annotations.json     # highlights, ink, sticky notes, page notes for that PDF
  trash/                        # recoverable deletions
  exports/                      # flattened annotated PDFs, zip backups
```

- `<uuid>` is a stable resource ID generated at import time. File names never depend on user-editable titles.
- Paths stored in metadata are **app-relative** to the workspace root, never absolute.
- `data/index.json` holds subjects, folders, tags, exams, goals, milestones, check-ins, focus sessions, flashcards, and review state. One file, not one per entity — this is critical for performance (see §6).
- `files/<uuid>.annotations.json` is created lazily, only for PDFs the student actually annotates.

### 3.2 File operations

All sidecar writes use **temp-then-replace**:

1. Write to `<target>.tmp` through `ContentResolver`.
2. Verify the write (size / parse check).
3. Replace the original via `DocumentsContract`/`DocumentFile` rename or delete-then-rename.
4. Update the in-memory model and the Room cache only after success.

This prevents a crash from leaving a record pointing to a missing or corrupt file. Every operation is verified, and failures surface a non-destructive error rather than silently discarding data.

### 3.3 Original files

Import is always `copy`, never `move`. The source document picked from the phone's storage is never renamed, overwritten, or deleted. Re-importing the same document creates a new resource with a new stable ID; it never overwrites an existing workspace file.

### 3.4 Uninstall and reconnect

- Files and sidecars live in shared storage and are **not removed** by uninstalling the app.
- The persistable URI grant **is** removed, and the private profile registry is lost.
- After reinstall the student re-selects each workspace folder. The app reads `profile.json` and `manifest.json` from the folder, reconstructs the profile, and rebuilds the Room cache from `index.json`.
- The UI explains this clearly before and after uninstall-related actions.

---

## 4. Profiles

- A profile = `{ id, name, workspaceUri, createdAt, theme? }`.
- Names are free-form, user-defined — no preset categories.
- Each profile has fully separate subjects, folders, tags, exams, goals, check-ins, focus sessions, flashcards, and resources.
- The active profile is kept in memory; switching profiles flushes dirty data and rebinds the app to the new workspace URI.
- The app detects duplicate folders by reading `profile.json` and warns if two profiles point at the same workspace.
- The list of profile URIs is held in app-private `SharedPreferences` (with persistable grants). This registry is disposable: if it is lost, re-selecting the folders restores everything.

**Data model note:** every domain table carries an implicit profile scope via the active workspace; profile switching swaps the active repository, so no `profile_id` column is needed inside `index.json`.

---

## 5. Domain data model (stored in `index.json` + mirrored in Room)

| Entity | Key fields |
|---|---|
| `Subject` | id, name, colour, archived |
| `WorkspaceFolder` | id, name, parentId |
| `Tag` | id, name, colour |
| `Resource` | id, displayName, relativePath, type, subjectId, folderId, tagIds, addedAt |
| `Exam / FixedDate` | id, title, date, subjectId, notes |
| `Goal` | id, title, subjectId, priority, startDate, targetDate/duration, progress, completed |
| `Milestone` | id, goalId, title, done, order |
| `CheckIn` | date (unique per day), choice ∈ {Full, Medium, Low, F-tier}, optional note |
| `FocusSession` | id, startedAt, durationMinutes, subjectId, completed |
| `Flashcard` | id, subjectId, front, back, createdAt |
| `ReviewState` | flashcardId, dueAt, interval, ease, lastRating ∈ {Again, Hard, Good, Easy} |
| `Annotation` | resourceId, page, type ∈ {highlight, ink, note}, normalised coordinates, colour, text, createdAt |
| `Settings` | timer durations, theme, active profile |

Important semantics:

- A day with no check-in stays **blank** in `index.json`. It is never stored as zero, failure, or punishment.
- Check-in choices are exactly four neutral labels: Full, Medium, Low, F-tier.
- Ratings are exactly four: Again, Hard, Good, Easy.
- Countdowns and pace estimates are computed from actual dates and are labelled transparently.

---

## 6. Performance design

The dominant cost is the number of document-provider transactions, not the volume of data.

1. **One index file, not one file per entity.** All structured data is a single `index.json` per profile. Annotations are one file per annotated PDF.
2. **Load once, keep in memory.** On profile open, `index.json` is read a single time into an in-memory model. All UI reads are instant.
3. **Debounced write-back.** Edits mark state dirty and flush after ~1–2 s of inactivity, on `onPause`/`onStop`, and before destructive operations. Never write on every tap or stroke.
4. **Room as the query engine.** All sorting, filtering, countdowns, weekly summaries, subject progress, and review-queue scheduling run against the Room cache, which is updated synchronously on every change.
5. **Manifest-based cold start.** `manifest.json` stores file sizes and mtimes. On launch the app compares them with the cache and re-reads a sidecar only when it actually changed.
6. **Lazy PDF work.** Only the active PDF's annotation sidecar is loaded. `PdfRenderer` uses `ContentResolver.openFileDescriptor(uri, "r")` when the provider supplies a seekable descriptor; if it returns a pipe, the PDF is copied once into `cacheDir` as a disposable render cache.
7. **Bitmap LRU cache.** Rendered pages are cached by `(resourceId, page, zoom)` so scrolling does not re-render.
8. **Off-main-thread I/O.** All SAF reads/writes, JSON parsing, and PDF copies run on coroutine I/O dispatchers.
9. **Crash window mitigation.** A small append-only journal file can record critical changes immediately, then be compacted into `index.json`. This narrows the window between an in-memory edit and its sidecar flush.

---

## 7. Module / package structure

```
app/src/main/java/com/aurelia/study/
  AureliaApplication.kt          # DI setup (Koin), notification/worker init
  di/                            # Koin modules
  domain/
    model/                       # domain entities (§5)
    usecase/                     # CheckInUseCase, WeeklySummaryUseCase, ReviewQueueUseCase, ...
  data/
    workspace/
      SafWorkspace.kt            # tree pick, persistable permission, reconnect
      DocumentStore.kt           # copy, list, rename, trash, verify
      SidecarRepository.kt       # JSON read/write, temp-then-replace, journal
      WorkspaceManifest.kt       # mtime/size comparison, rebuild detection
    cache/
      StudyDatabase.kt           # Room
      dao/, entities/, mappers/
    repository/
      StudyRepository.kt         # merges in-memory model + cache + sidecars
      ProfileRepository.kt
      PdfRepository.kt
  pdf/
    PdfPageRenderer.kt           # PdfRenderer + LRU bitmap cache
    AnnotationCanvas.kt          # Compose Canvas overlay, normalised coordinates
    PdfFlattener.kt              # export annotated copy as a NEW pdf
  ui/
    navigation/                  # Compose Navigation graph
    today/                       # dashboard, countdown, next action, timer, check-in
    subjects/                    # subjects, folders, tags, resources
    library/                     # workspace browser, import, trash
    calendar/                    # fixed dates, exams, goal targets
    focus/                       # Pomodoro timer, session history
    weekly/                      # weekly summary and reflection
    flashcards/                  # cards, review queue, ratings
    profiles/                    # profile management, folder connection
    settings/                    # backup/export, restore, uninstall guidance
    theme/                       # Material 3, calm editorial styling
  util/                          # UUIDs, dates, debounce, result types
```

UI is Compose-only; ViewModels expose `StateFlow<UiState>` and consume use cases. Repository methods are `suspend` or return `Flow`.

---

## 8. Feature-to-implementation map

| Product plan feature | Implementation |
|---|---|
| 1. Today dashboard | `ui/today`; countdown from `Exam.date`; next-action heuristic in `usecase`; timer in `ui/focus` reused inline |
| 2. Subjects/folders/tags/materials | `ui/subjects` + `index.json` entities + Room DAOs |
| 3. Library & safe import | `SafWorkspace` + `DocumentStore`; copy into `files/`; trash folder; reconnect flow |
| 4. Exams, dates, goals, milestones, pace | domain models + `GoalPaceUseCase`; target dates surfaced in calendar |
| 5. Calendar | `ui/calendar` aggregates fixed dates, exams, goal targets |
| 6. Focus timer & sessions | `ui/focus`; foreground-friendly timer state; sessions persisted in `index.json` |
| 7. Daily check-ins | `ui/today` + four neutral choices; blank days absent from data |
| 8. Weekly summaries | `WeeklySummaryUseCase` over Room; missed days counted separately; reflection prompt |
| 9. Flashcards & review queue | `ui/flashcards`; `ReviewState`; scheduler with Again/Hard/Good/Easy |
| 10. PDF viewing/annotation/notes | `pdf/PdfPageRenderer` + `AnnotationCanvas` + `annotations.json`; flatten export |
| Export/backup/restore | Workspace folder copy + zip export/import in `ui/settings` |

---

## 9. PDF annotation subsystem

- Annotation coordinates are **normalised to the page** (0–1 range), so highlights and ink stay aligned across zoom levels and screen sizes.
- Types: `highlight` (rect + colour), `ink` (list of normalised points + colour + stroke width), `note` (point + text), `page note` (page number + text).
- All annotations for one PDF are stored in that resource's `annotations.json` sidecar.
- Export: `PdfFlattener` renders each page plus its annotations into a new PDF written to `exports/` or a user-chosen location via SAF. It **never overwrites the original**.
- Honest limitation: a bitmap-flattened export does not preserve selectable PDF text. The UI must say this. Full text editing and reflow are out of scope for the first release and must never be implied.

---

## 10. Data safety, privacy, reliability

- Only scoped SAF permissions are requested; no broad external-storage access.
- Import copies; originals are never modified.
- Writes are atomic (temp → verify → replace) and verified.
- Destructive actions are confirmed and recoverable through `trash/`.
- Backup = copy the workspace folder. Restore = select it. Zip export/import is a convenience.
- The app explains that workspace files survive uninstall but the folder must be re-selected afterwards, and that any private cache is disposable.
- No analytics, no account, no network calls.

---

## 11. Build and delivery

- **Tooling:** Android Studio, Gradle Kotlin DSL, `gradle/libs.versions.toml` version catalog.
- **Language/UI:** Kotlin, Jetpack Compose, Material 3.
- **DI:** Koin. **Async:** Coroutines + Flow. **DB:** Room. **JSON:** kotlinx.serialization.
- **SDK:** `minSdk 24`; target the latest stable Android SDK.
- **Testing:** JUnit + Turbine for flows, Compose UI tests for critical screens, and repository tests against a temporary document provider.
- **Early spike (do first):** render a PDF page with `PdfRenderer`, draw a highlight and pen stroke on a Compose `Canvas`, persist them to an `annotations.json` sidecar through SAF, then read them back. This validates the riskiest path before feature work.
- **APK:** only announce an available build after `assembleRelease` succeeds and the APK is signed.

---

## 12. Risks and mitigations

| Risk | Mitigation |
|---|---|
| SAF permission revoked by user or after uninstall | Detect `SecurityException`, show reconnect-workspace flow; never treat inaccessible folder as empty |
| Student moves/deletes the workspace folder manually | Detect missing manifest/profile file; offer reselect or recreate; no silent data loss |
| Crash between in-memory edit and sidecar flush | Debounce + lifecycle flush + optional journal; Room cache rebuilt from last good sidecar |
| Many small files through ContentResolver are slow | Single `index.json`, lazy annotation sidecars, Room for queries, manifest for cold start |
| Flattened PDF export loses selectable text | Disclose in UI; keep original PDF and editable annotations in workspace |
| Large PDFs cause memory pressure | `openFileDescriptor` when seekable, disposable cache copy otherwise, LRU bitmaps, release renderer on dispose |
| Duplicate profile folders | Read `profile.json` id and warn before connecting |
| Unsupportable provider (no rename, pipe-only fd) | Capability detection with graceful fallbacks and clear errors |

---

## 13. Implementation phases

1. Foundation: Gradle project, Koin, Room, theme, navigation shell.
2. Workspace/SAF: folder connection, sidecar repository, manifest, reconnect, trash.
3. **PDF spike** (render → annotate → sidecar → readback).
4. Today dashboard, deadlines, goals.
5. Subjects, folders, tags, library, safe import, PDF viewing.
6. Focus timer, sessions, check-ins, weekly summaries.
7. Flashcards and review queue.
8. Annotation tools and flatten export.
9. Backup/restore/zip export, uninstall guidance, polish and accessibility pass.
10. Release build and APK verification.
