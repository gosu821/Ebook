# XAU Ebook App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the Android app "XAU EBOOK" that lets the user study the 10-week gold-trading roadmap and Babypips notes offline, track progress, ask an AI mentor (any provider, or via share to Claude/Gemini apps), and receive new lessons over the air from the public repo.

**Architecture:** Single-module Android app (Kotlin, Jetpack Compose). Pure-Kotlin logic (content parsing/updating, progress rules, AI request adapters, mentor context, release check) lives in plain classes with JVM unit tests; Compose UI sits on top. Lesson content lives in repo-root `content/` (JSON + Markdown), is copied into the APK's assets at build time, and is fetched at runtime from `raw.githubusercontent.com`.

**Tech Stack:** Kotlin 2.1.0, AGP 8.7.3, Gradle 8.11.1 (via `gradle/actions/setup-gradle`, no wrapper jar), Compose BOM 2024.12.01, Material3, Navigation Compose, kotlinx.serialization 1.7.3, OkHttp 4.12.0, DataStore Preferences 1.1.1, androidx.security-crypto 1.1.0-alpha06, JUnit 4, OkHttp MockWebServer. Python 3 (CI only) for the content validator. minSdk 26, target/compile SDK 35.

**Spec:** `docs/superpowers/specs/2026-12-09-ebook-trading-app-design.md`

## Global Constraints

- Package `com.gosu821.ebook`; app name shown "XAU EBOOK".
- UI language Vietnamese. Dark theme only. Colors: background `#000000`, text `#FFFFFF`, secondary `#8A8A8A`, single accent `#D71921` used only for status (current lesson, wrong quiz, errors).
- Fonts bundled in `res/font`: Doto (dot-matrix, only for unaccented labels/numbers), Space Mono (uppercase spaced labels and accented headings), Inter (body text). All OFL; add their OFL licence files under `app/src/main/assets/licenses/`.
- Repo is public: never commit any API key, keystore, or personal data. AI keys only entered by the user, stored encrypted on device.
- Content base URL: `https://raw.githubusercontent.com/gosu821/ebook/main/content/`. Releases API: `https://api.github.com/repos/gosu821/ebook/releases/latest`. No GitHub token anywhere.
- Content and progress ids are stable strings; progress is keyed by id only.
- Mentor never gives buy/sell signals (enforced in `content/mentor/system_prompt.md`).
- No local Android build in the agent sandbox (no network for Maven). Every "run tests" step means: push the branch, then read the CI result with `gh run list --branch <b> -L1` and `gh run view <id> --log-failed`. CI workflow `ci.yml` runs `gradle testDebugUnitTest` and `python3 tools/validate_content.py` and `python3 -m pytest tools`.
- Out of scope for v1: trade journal, scheduled notifications, real-time prices, iOS, WebView of claude.ai.

## Review Focus

1. Content download interrupted or a downloaded file is malformed → app keeps using the previous content set unchanged (test in Task 2: `apply_keepsOldContent_whenAFileFailsToParse`).
2. An update removes or renames a lesson/task/quiz id the user had progress on → no crash, stale progress ignored, current lesson moves to next unfinished (test in Task 3: `currentLesson_skipsUnknownIds`).
3. First launch with no network → bundled asset content is shown (test in Task 2: `load_fallsBackToBundled_whenNoLocalCopy`).
4. AI provider answers with an error body (401 wrong key, 429 quota) → a Vietnamese message, not a stack trace (test in Task 4: `parseError_maps401And429ToVietnamese`).
5. Release tags compared as text would rank `v0.10.0` below `v0.9.0` → numeric semver compare (test in Task 6: `isNewer_comparesNumerically`).

---

### Task 1: Project scaffold, content model and parser, CI

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/gosu821/ebook/MainActivity.kt` (empty Compose screen "XAU EBOOK")
- Create: `app/src/main/java/com/gosu821/ebook/content/Model.kt`, `content/ContentParser.kt`
- Create: `.github/workflows/ci.yml`, `.gitignore` (ignore `*.jks`, `*.keystore`, `local.properties`, `build/`)
- Test: `app/src/test/java/com/gosu821/ebook/content/ContentParserTest.kt`

**Interfaces:**
- Produces (`Model.kt`, all `@Serializable`):
  - `Manifest(contentVersion: Int, updatedAt: String, files: List<ManifestFile>)`, `ManifestFile(path: String, sha256: String)`
  - `Roadmap(phases: List<Phase>)`, `Phase(id: String, title: String, weeks: String, lessonIds: List<String>, milestones: List<Milestone>)`, `Milestone(id: String, text: String)`
  - `Lesson(id: String, title: String, kind: LessonKind, blocks: List<Block>, tasks: List<Task> = emptyList(), quiz: List<Quiz> = emptyList())`, `enum LessonKind { ROADMAP, NOTE }`
  - `Block(type: BlockType, markdown: String)`, `enum BlockType { EXPLAIN, WHY, EXAMPLE, APPLY_GOLD, TASKS, TABLE, FORMULA, TEXT }` (JSON names lowercase: `explain`, `apply_gold`…)
  - `Task(id: String, text: String)`, `Quiz(id: String, question: String, answer: String)`
  - `GlossaryEntry(term: String, meaning: String, source: String)`
  - `ContentSet(manifest: Manifest, roadmap: Roadmap, lessons: Map<String, Lesson>, glossary: List<GlossaryEntry>, mentorPrompt: String)`
- Produces (`ContentParser.kt`): `object ContentParser { fun manifest(json: String): Manifest; fun roadmap(json: String): Roadmap; fun lesson(json: String): Lesson; fun glossary(json: String): List<GlossaryEntry> }` — throws `ContentFormatException(message: String)` on bad JSON or missing required field; ignores unknown keys.
- Build: a Gradle `Copy` task `copyContent` copies `../content` into `app/src/main/assets/content` (generated, git-ignored) and runs before `preBuild`.

- [ ] **Step 1: Write failing tests** in `ContentParserTest`:
  - `lesson_parsesBlocksTasksQuiz`: parse a lesson JSON with id `"w2-l2.5"`, kind `"roadmap"`, two blocks (`explain`, `apply_gold`), one task `t1`, one quiz `q1` → assert `lesson.id == "w2-l2.5"`, `lesson.blocks[1].type == BlockType.APPLY_GOLD`, `lesson.quiz.single().id == "q1"`.
  - `lesson_ignoresUnknownKeys`: extra key `"future": 1` parses without error.
  - `lesson_missingId_throws`: `assertThrows(ContentFormatException::class.java) { ContentParser.lesson("""{"title":"x","kind":"note","blocks":[]}""") }`.
  - `manifest_parsesVersionAndFiles`: `contentVersion == 3`, `files.first().path == "roadmap.json"`.
- [ ] **Step 2: Push branch `build/v1`, confirm CI fails** on unresolved `ContentParser` (compile error in test). This first push also proves the CI workflow runs.
- [ ] **Step 3: Implement** `Model.kt` and `ContentParser` with `Json { ignoreUnknownKeys = true }`, wrapping `SerializationException`/`IllegalArgumentException` into `ContentFormatException`.
- [ ] **Step 4: Push, confirm CI green** (`testDebugUnitTest` PASS).
- [ ] **Step 5: Commit** `feat: scaffold app, content model and parser, CI`.

### Task 2: Content repository and over-the-air updater

**Files:**
- Create: `content/ContentSource.kt`, `content/ContentUpdater.kt`, `content/ContentRepository.kt`
- Test: `app/src/test/java/com/gosu821/ebook/content/ContentUpdaterTest.kt`, `ContentRepositoryTest.kt`

**Interfaces:**
- Consumes: Task 1 model and `ContentParser`.
- Produces:
  - `interface ContentSource { fun read(path: String): String? }` — `null` when missing/unreachable. Implementations: `AssetContentSource(assets: AssetManager)` (prefix `content/`), `DirContentSource(dir: File)`, `HttpContentSource(client: OkHttpClient, baseUrl: String)`.
  - `object ContentUpdater { fun isNewer(local: Manifest?, remote: Manifest): Boolean; fun filesToFetch(local: Manifest?, remote: Manifest): List<String> }` — `filesToFetch` returns paths whose sha256 differs or are new; all paths when `local == null`.
  - `class ContentRepository(bundled: ContentSource, localDir: File, remote: ContentSource) { fun load(): ContentSet; suspend fun update(): UpdateResult }`, `sealed interface UpdateResult { data class Updated(val newLessons: Int): UpdateResult; data object UpToDate: UpdateResult; data class Failed(val reason: String): UpdateResult }`.
- `load()` reads from `localDir` if it holds a complete, parseable set, else from `bundled`. `update()` downloads changed files into `localDir/staging`, verifies sha256 and parses every file, then atomically swaps `staging` → `current` (rename); any failure deletes staging and returns `Failed`, leaving `current` untouched. `newLessons` = lesson ids in remote roadmap not in previous roadmap.

- [ ] **Step 1: Write failing tests:**
  - `isNewer_trueOnlyWhenRemoteVersionGreater`: (null, v1) → true; (v2, v2) → false; (v3, v2) → false.
  - `filesToFetch_returnsChangedAndNewOnly`: local {a:h1, b:h2}, remote {a:h1, b:h9, c:h3} → `["b", "c"]`.
  - `load_fallsBackToBundled_whenNoLocalCopy`: empty temp dir + fake bundled source with one lesson → `load().lessons.keys == setOf("w1-l1.1")`.
  - `update_appliesNewContent`: fake remote with version 2 and an extra lesson → result `Updated(newLessons = 1)`, next `load()` contains it.
  - `apply_keepsOldContent_whenAFileFailsToParse`: remote manifest v2 lists a lesson whose body is `"{not json"` → result is `Failed`, `load().manifest.contentVersion == 1`.
  - `update_failsOnShaMismatch`: remote file content does not match manifest sha256 → `Failed`, old content kept.
- [ ] **Step 2: Push, confirm CI fails** (classes missing).
- [ ] **Step 3: Implement** the three files (sha256 via `MessageDigest`, hex lowercase).
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: content repository with atomic OTA update`.

### Task 3: Progress store and current-lesson rule

**Files:**
- Create: `progress/Progress.kt`, `progress/ProgressStore.kt` (DataStore implementation), `progress/ProgressRules.kt`
- Test: `app/src/test/java/com/gosu821/ebook/progress/ProgressRulesTest.kt`

**Interfaces:**
- Produces:
  - `data class Progress(val doneTasks: Set<String>, val quizAnswers: Map<String, String>, val revealedQuiz: Set<String>, val doneLessons: Set<String>, val doneMilestones: Set<String>, val pinnedLessonId: String?)` — task/quiz ids are namespaced `"<lessonId>/<taskId>"`.
  - `interface ProgressStore { val progress: Flow<Progress>; suspend fun update(transform: (Progress) -> Progress) }`, implemented by `DataStoreProgressStore(context)` storing `Progress` as one JSON string preference.
  - `object ProgressRules { fun currentLessonId(roadmap: Roadmap, progress: Progress): String?; fun phaseCompletion(phase: Phase, progress: Progress): Pair<Int, Int>; fun exportText(content: ContentSet, progress: Progress): String }`
- `currentLessonId`: pinned id if it exists in the roadmap, else first lesson id (roadmap order) not in `doneLessons`, else `null`.

- [ ] **Step 1: Write failing tests:**
  - `currentLesson_isFirstUnfinished`: lessons [a, b, c], done {a} → `"b"`.
  - `currentLesson_prefersPinned`: pinned `"c"` → `"c"`.
  - `currentLesson_skipsUnknownIds`: done {"old-id", a}, pinned `"gone"` → `"b"` (no exception).
  - `phaseCompletion_countsLessons`: phase with 3 lessons, 2 done → `(2, 3)`.
  - `exportText_listsDoneLessonsAndQuizAnswers`: output contains lesson title and the user's quiz answer text.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: progress store and rules`.

### Task 4: AI provider adapters

**Files:**
- Create: `ai/ProviderConfig.kt`, `ai/ChatRequests.kt`, `ai/AiClient.kt`, `ai/ProviderStore.kt` (EncryptedSharedPreferences)
- Test: `app/src/test/java/com/gosu821/ebook/ai/ChatRequestsTest.kt`, `AiClientTest.kt` (MockWebServer)

**Interfaces:**
- Produces:
  - `enum class ProviderType { OPENAI_COMPATIBLE, ANTHROPIC }`
  - `@Serializable data class ProviderConfig(val id: String, val name: String, val type: ProviderType, val baseUrl: String, val apiKey: String, val models: List<String>, val thinkingModel: String? = null, val thinkingSupported: Boolean = true)`
  - `data class ChatMessage(val role: String, val text: String)` (`"user"` | `"assistant"`)
  - `data class HttpSpec(val url: String, val headers: Map<String, String>, val body: String)`
  - `object ChatRequests { fun build(cfg: ProviderConfig, model: String, thinking: Boolean, system: String, messages: List<ChatMessage>): HttpSpec; fun parseReply(type: ProviderType, json: String): String; fun parseError(type: ProviderType, httpCode: Int, body: String): String }`
  - `class AiClient(client: OkHttpClient) { suspend fun send(cfg: ProviderConfig, model: String, thinking: Boolean, system: String, messages: List<ChatMessage>): Result<String> }`
  - `val PROVIDER_PRESETS: List<ProviderConfig>` (empty key): Claude `https://api.anthropic.com` ANTHROPIC; Gemini `https://generativelanguage.googleapis.com/v1beta/openai` OPENAI_COMPATIBLE; DeepSeek `https://api.deepseek.com` OPENAI_COMPATIBLE with `thinkingModel = "deepseek-reasoner"`; OpenRouter `https://openrouter.ai/api/v1` OPENAI_COMPATIBLE. Model lists are user-editable; presets ship with none hard-coded except DeepSeek's `deepseek-chat`.
- Request rules:
  - ANTHROPIC: POST `{baseUrl}/v1/messages`, headers `x-api-key`, `anthropic-version: 2023-06-01`, `content-type: application/json`; body has `model`, `max_tokens` (4096; 16000 when thinking), `system`, `messages`; when `thinking` → `"thinking": {"type":"enabled","budget_tokens": 8000}`. `parseReply` joins all `content[]` items with `type == "text"` (skips `thinking` blocks).
  - OPENAI_COMPATIBLE: POST `{baseUrl}/chat/completions`, header `Authorization: Bearer <key>`; system goes first as a `system` message; when `thinking` and `thinkingModel != null` → use `thinkingModel` as model; when `thinking` and `thinkingModel == null` → add `"reasoning_effort": "medium"`. `parseReply` = `choices[0].message.content`.
  - `parseError`: 401/403 → "Key AI không đúng hoặc đã bị thu hồi. Kiểm tra lại trong Cài đặt."; 429 → "Đã hết lượt dùng của provider này. Thử lại sau hoặc dùng nút Hỏi qua app Claude/Gemini."; others → "Lỗi từ provider (mã <code>)." + the provider's `error.message` if present.

- [ ] **Step 1: Write failing tests:**
  - `anthropic_buildsHeadersAndThinking`: thinking=true → url ends `/v1/messages`, headers contain `x-api-key` and `anthropic-version`, body JSON has `thinking.budget_tokens == 8000` and `max_tokens == 16000`.
  - `anthropic_noThinkingFieldWhenOff`: body has no `thinking` key, `max_tokens == 4096`.
  - `openai_usesThinkingModelWhenSet`: DeepSeek preset + thinking → body `model == "deepseek-reasoner"`, no `reasoning_effort`.
  - `openai_addsReasoningEffortWhenNoThinkingModel`: Gemini preset + thinking → `reasoning_effort == "medium"`, model unchanged.
  - `openai_systemIsFirstMessage`.
  - `anthropic_parseReply_skipsThinkingBlocks`: content `[{type:thinking}, {type:text,text:"Chào"}]` → `"Chào"`.
  - `parseError_maps401And429ToVietnamese`.
  - `AiClientTest.send_returnsReply` and `send_returnsFailureWithVietnameseMessageOn429` against MockWebServer.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement.** `ProviderStore` (not unit-tested; Android-only) saves `List<ProviderConfig>` as JSON in EncryptedSharedPreferences file `providers`.
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: AI provider adapters for Anthropic and OpenAI-compatible APIs`.

### Task 5: Mentor context and share text

**Files:**
- Create: `mentor/MentorContext.kt`
- Test: `app/src/test/java/com/gosu821/ebook/mentor/MentorContextTest.kt`

**Interfaces:**
- Consumes: `ContentSet`, `Lesson`, `Progress`.
- Produces: `object MentorContext { fun system(content: ContentSet, lesson: Lesson?, progress: Progress): String; fun shareText(content: ContentSet, lesson: Lesson?, progress: Progress, question: String): String }`
- `system` = `content.mentorPrompt` + "\n\n## Bài đang học\n" + lesson title and its block markdown + "\n\n## Quiz của học viên\n" (each quiz: question, the user's answer or "(chưa trả lời)", the correct answer) + glossary entries whose term appears in the lesson text. Capped at 12 000 characters (truncate lesson blocks first, never the prompt or quiz section).
- `shareText` = a short Vietnamese preamble "Bạn là mentor trading vàng của mình…" + the same lesson/quiz sections + "\n\nCâu hỏi: " + question.

- [ ] **Step 1: Write failing tests:**
  - `system_includesPromptLessonAndUserAnswer`: contains mentorPrompt, lesson title, user answer "mình bán đồng yên", and correct answer.
  - `system_marksUnansweredQuiz`: contains "(chưa trả lời)".
  - `system_includesOnlyRelevantGlossary`: lesson mentions "spread" → contains that entry, not an unrelated term.
  - `system_isCapped_keepsQuizSection`: huge lesson → length ≤ 12 000 and still contains the quiz header.
  - `shareText_endsWithQuestion`.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: mentor context and share text`.

### Task 6: App update checker

**Files:**
- Create: `update/ReleaseChecker.kt`, `update/ApkInstaller.kt` (Android-only: download to cache, FileProvider, `ACTION_VIEW` install intent)
- Modify: `AndroidManifest.xml` (permission `REQUEST_INSTALL_PACKAGES`, `INTERNET`, FileProvider with `res/xml/file_paths.xml`)
- Test: `app/src/test/java/com/gosu821/ebook/update/ReleaseCheckerTest.kt`

**Interfaces:**
- Produces: `data class ReleaseInfo(val tag: String, val apkUrl: String, val notes: String)`; `object ReleaseChecker { fun parse(json: String): ReleaseInfo?; fun isNewer(currentVersionName: String, tag: String): Boolean }`
- `parse` picks the first asset whose name ends with `.apk` (`browser_download_url`); returns `null` if none. `isNewer` strips a leading `v`, compares dot-separated integers numerically, missing parts = 0, non-numeric → false.
- Release tag format: `v<versionName>`, e.g. `v0.1.0`.

- [ ] **Step 1: Write failing tests:** `parse_picksApkAsset`, `parse_nullWithoutApk`, `isNewer_comparesNumerically` (`"0.9.0"` vs `"v0.10.0"` → true; `"0.10.0"` vs `"v0.9.0"` → false; equal → false; `"0.1"` vs `"v0.1.0"` → false).
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: release checker and in-app installer`.

### Task 7: Seed content and content validator

**Files:**
- Create: `content/manifest.json`, `content/roadmap.json`, `content/lessons/*.json` (one per roadmap lesson: w1-l1.1 … w9-l10.2, plus weekly practice/milestone pages as lessons where the doc has them), `content/notes/bp-01.json` … `bp-07.json` (Babypips Preschool notes 1–7), `content/glossary.json`, `content/mentor/system_prompt.md`
- Create: `tools/validate_content.py`, `tools/build_manifest.py`, `tools/test_validate_content.py`

**Interfaces:**
- Consumes: Task 1 JSON shape (lowercase block types, `kind: "roadmap" | "note"`).
- Produces: `python3 tools/build_manifest.py` rewrites `content/manifest.json` (bumps `contentVersion` by 1, sets `updatedAt`, recomputes sha256 of every file except manifest). `python3 tools/validate_content.py` exits 0 or prints each problem and exits 1. Checks: every file parses; required fields; ids unique across lessons; task/quiz ids unique within a lesson; every `roadmap.json` lessonId has a file; manifest lists every file with correct sha256.
- Source of truth for text: the Claude doc "Lộ trình Tự học Trading Vàng – 10 tuần" (tabs main + "Ghi chú Babypips"), read with the docs tools at execution time; copy text faithfully (keep the user's own edits; drop the user's typed quiz attempts inside toggles — those become progress, not content). Mentor prompt: Vietnamese, mentor role, follow the roadmap's rules (1% risk, SL always, avoid news), never give buy/sell signals or financial advice, short answers ending with one check question.

- [ ] **Step 1: Write failing pytest** `tools/test_validate_content.py`: `test_valid_fixture_passes`, `test_duplicate_lesson_id_fails`, `test_missing_lesson_file_fails`, `test_sha_mismatch_fails` (fixtures built in `tmp_path`).
- [ ] **Step 2: Push, confirm CI fails** (validator missing).
- [ ] **Step 3: Implement** both scripts, then write the seed content and run `build_manifest.py`.
- [ ] **Step 4: Push, confirm CI green** (pytest + validator on real `content/` + unit tests).
- [ ] **Step 5: Commit** `feat: seed content up to current lesson and validator`.

### Task 7b: Progress log, merge and GitHub sync (spec §7.8)

**Files:**
- Create: `progress/ProgressLog.kt`, `sync/GitHubProgressSync.kt`, `sync/SyncSettings.kt` (EncryptedSharedPreferences: token)
- Modify: `progress/ProgressStore.kt` (persist `ProgressLog`; `progress` flow = `log.toProgress()`; `update` records diffs with `System.currentTimeMillis()`; add `suspend fun replaceLog(log: ProgressLog)` and `val log: Flow<ProgressLog>`)
- Create: `tools/progress_tool.py`, `tools/test_progress_tool.py`, `docs/PROGRESS_SYNC.md`
- Test: `app/src/test/java/com/gosu821/ebook/progress/ProgressLogTest.kt`, `app/src/test/java/com/gosu821/ebook/sync/GitHubProgressSyncTest.kt`

**Interfaces:**
- `@Serializable data class Entry(val v: String, val t: Long, val d: Boolean = false)`; `@Serializable data class ProgressLog(val schema: Int = 1, val entries: Map<String, Entry> = emptyMap())` with `fun toProgress(): Progress`, `fun merge(remote: ProgressLog): ProgressLog`, `fun toJson(): String`, `companion fun fromJson(text: String): ProgressLog` (bad JSON → empty), `companion fun record(log: ProgressLog, old: Progress, new: Progress, now: Long): ProgressLog`.
- `sealed interface SyncResult { data class Synced(val log: ProgressLog, val pushed: Boolean); data object NoToken; data object Offline; data class AuthError(val message: String); data class Failed(val message: String) }`
- `class GitHubProgressSync(client: OkHttpClient, apiBase: String = "https://api.github.com", repo: String = "gosu821/ebook-progress", path: String = "progress.json") { suspend fun sync(local: ProgressLog, token: String?): SyncResult }` — GET contents (404 = no file yet), merge, PUT base64 content with `sha` when the merged log differs from remote; 409/422 → one retry from GET.
- `tools/progress_tool.py`: `load(path) -> dict`, `merge(a, b) -> dict`, `set_entry(log, key, value, now_ms, deleted=False) -> dict`, CLI `python3 tools/progress_tool.py <progress.json> show|set <key> <value>|done <key>|undo <key>`.

- [ ] **Step 1: Write failing tests:** `record_addsEntriesForNewItems`, `record_tombstonesRemovedItems` (untick task → `d=true`, `toProgress` drops it), `merge_newerTimestampWins`, `merge_tieKeepsRemote`, `merge_keepsEntriesOnlyOnOneSide`, `toProgress_roundTrip`, `fromJson_badJson_isEmpty`; sync (MockWebServer): `sync_noToken`, `sync_createsFileWhen404` (PUT without sha), `sync_mergesAndPushesWithSha`, `sync_noPushWhenUnchanged`, `sync_retriesOnceOn409`, `sync_401IsAuthError`; pytest: `test_merge_matches_kotlin_rules`, `test_set_and_undo`.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5:** Seed `progress.json` in `ebook-progress` with what the user has already done (see conversation), commit, push.
- [ ] **Step 6: Commit** `feat: two-way progress sync via private repo`.

### Task 8: Nothing theme and components

**Files:**
- Create: `ui/theme/Theme.kt`, `ui/theme/Type.kt`, `ui/components/DotDivider.kt`, `ui/components/DotProgress.kt`, `ui/components/DotIcon.kt`, `ui/components/NCard.kt`, `ui/components/MarkdownText.kt`, `res/font/*`, `assets/licenses/*`
- Test: `app/src/test/java/com/gosu821/ebook/ui/MarkdownBlocksTest.kt`

**Interfaces:**
- Produces: `@Composable fun XauTheme(content: @Composable () -> Unit)`; `DotDivider(modifier)`; `DotProgress(done: Int, total: Int, modifier)` (accent dot for the current one); `DotIcon(kind: DotIconKind, modifier)` with kinds `HOME, ROADMAP, NOTES, MENTOR, SETTINGS, CHECK, LOCK`; `NCard(modifier, content)`; `MarkdownText(markdown: String, modifier)` supporting paragraphs, bold, bullets (nested), numbered lists, pipe tables, fenced `latex` shown as monospace text, links.
- `MarkdownText` is backed by a pure function `MarkdownBlocks.parse(md: String): List<MdBlock>` (`Paragraph`, `Bullet(level)`, `Numbered`, `Table(rows)`, `Code(lang, text)`) — that is what gets unit-tested.
- Headings: `SectionTitle(text)` picks Doto when `text` is plain ASCII, else Space Mono uppercase.

- [ ] **Step 1: Write failing tests:** `parse_bulletsAndNested`, `parse_pipeTable` (header + 2 rows → `Table` with 3 rows, 3 cells each), `parse_latexFence`, `isAsciiLabel("XAU/USD") == true`, `isAsciiLabel("HÔM NAY") == false`.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement**, fonts downloaded from Google Fonts' repo into `res/font` at implementation time.
- [ ] **Step 4: Push, confirm CI green.**
- [ ] **Step 5: Commit** `feat: Nothing-style theme and components`.

### Task 9: Screens, navigation and wiring

**Files:**
- Create: `ui/AppViewModel.kt`, `ui/nav/AppNav.kt`, `ui/screens/TodayScreen.kt`, `RoadmapScreen.kt`, `LessonScreen.kt`, `NotesScreen.kt`, `GlossaryScreen.kt`, `MentorScreen.kt`, `SettingsScreen.kt`, `OnboardingScreen.kt`, `mentor/ChatStore.kt`
- Modify: `MainActivity.kt`
- Test: `app/src/test/java/com/gosu821/ebook/ui/AppViewModelTest.kt`

**Interfaces:**
- Consumes: `ContentRepository`, `ProgressStore`, `ProgressRules`, `ProviderStore`, `AiClient`, `MentorContext`, `ReleaseChecker`, `GitHubProgressSync`, `SyncSettings` (sync on start, 10 s after changes, and from Settings "Đồng bộ ngay"; token field + test button in Settings).
- Produces: `class AppViewModel(repo, progressStore, providers, ai, releaseApi)` exposing `StateFlow<UiState>` where `UiState(content: ContentSet, progress: Progress, currentLessonId: String?, newLessonsBanner: Int, update: ReleaseInfo?, contentError: String?)`; actions `toggleTask(lessonId, taskId)`, `answerQuiz(lessonId, quizId, text)`, `revealQuiz(...)`, `markLessonDone(id)`, `pinLesson(id?)`, `refreshContent()`, `checkAppUpdate()`.
- `ChatStore`: one thread per lesson id (`"general"` when none), persisted as JSON in app files dir; `clear(threadId)`.
- Bottom nav labels: HÔM NAY · LỘ TRÌNH · GHI CHÚ · MENTOR; settings icon top-right. Onboarding (first launch only): "Thêm AI key (có thể bỏ qua)" → "Bắt đầu học".
- Mentor screen: provider + model dropdowns, THINKING switch (disabled with the note "Provider này không hỗ trợ thinking" when `cfg.thinkingSupported == false`; the user can toggle that flag in Settings), message list, input, buttons "Gửi" and "Hỏi qua app Claude/Gemini" (`Intent.ACTION_SEND`, `text/plain`, `Intent.createChooser`).

- [ ] **Step 1: Write failing tests** with fake repo/store: `init_loadsContentAndCurrentLesson`, `refreshContent_setsBannerOnUpdated`, `refreshContent_setsErrorOnFailed_keepsContent`, `toggleTask_persists`.
- [ ] **Step 2: Push, confirm CI fails.**
- [ ] **Step 3: Implement** view model, then screens.
- [ ] **Step 4: Push, confirm CI green**, and `assembleDebug` succeeds (CI job also uploads the debug APK as an artifact).
- [ ] **Step 5: Manual check** on the user's phone with the debug APK: open each tab, answer a quiz, toggle a task, switch to airplane mode and relaunch (content still shows), share to Claude. Record findings in the PR description.
- [ ] **Step 6: Commit** `feat: screens and navigation`.

### Task 10: Signed release workflow

**Files:**
- Create: `.github/workflows/release.yml`
- Modify: `app/build.gradle.kts` (release `signingConfig` from env vars `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; versionName `0.1.0`, versionCode 1)
- Create: `docs/RELEASE.md` (Vietnamese steps for adding the 4 secrets and tagging)

**Interfaces:**
- On push of tag `v*`: decode keystore from secret, `gradle assembleRelease`, upload `xau-ebook-<tag>.apk` to a GitHub Release for that tag. Fails with a clear message if any secret is missing.

- [ ] **Step 1:** Generate a keystore in the sandbox with `keytool` (outside the repo), deliver it and the four values to the user via a file sent to them, with `docs/RELEASE.md` steps to add them under repo Settings → Secrets and variables → Actions. Never commit it.
- [ ] **Step 2:** After the user confirms secrets are set, tag `v0.1.0` and push; confirm via `gh run list` that the release workflow succeeds and `gh api repos/gosu821/ebook/releases/latest --jq '.assets[].name'` lists the APK.
- [ ] **Step 3: Commit** `ci: signed release workflow`.

### Task 11: Content sync routine

**Files:**
- Create: `docs/CONTENT_SYNC.md` (for future Claude sessions)

- [ ] **Step 1:** Write the routine: after each study session in chat, update the Claude doc, then the matching file in `content/` (new lesson/note/glossary entries with new stable ids), run `python3 tools/build_manifest.py && python3 tools/validate_content.py`, commit "content: <what>" and push to `main`. Never change an existing id.
- [ ] **Step 2: Verify:** run `python3 tools/validate_content.py` on the current `content/` and confirm exit 0.
- [ ] **Step 3: Commit** `docs: content sync routine`.
