# Naizust Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

Russian strings in this plan are exact interface copy, poem text or search input.

**Goal:** An Android app where a poem is found in the library or added by the user, then written from memory with every line checked.

**Architecture:** One `:app` module. The rules (comparison, hints, parts, progress) are pure Kotlin without Android in the `core` package. The library is a ready-made read-only SQLite file produced by a Python script; the user's poems live in a separate Room database. Screens use Compose, each with its own ViewModel, and `AppContainer` passes the dependencies by hand.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room + KSP, kotlinx.serialization, JUnit 4, Robolectric; Python 3 + pytest for the library.

**Spec:** `docs/superpowers/specs/2026-12-27-poetry-app-design.md`

## Global Constraints

- `applicationId` and the package are `app.naizust`; the app name is «Наизусть». The identifier never changes again.
- `minSdk = 26`; `compileSdk` and `targetSdk` are the latest stable API.
- Versions are the latest stable ones, pinned in `gradle/libs.versions.toml`; no alpha/beta/rc.
- Checked on 2026-12-27: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00, Room 2.8.5, Navigation 2.10.2, Activity 1.13.1, Lifecycle 2.11.1, serialization-json 1.13.0, coroutines 1.11.0, Robolectric 4.18.1, androidx.test core 1.7.0 / ext-junit 1.3.0. If two versions are incompatible, take the nearest lower stable one and record it here.
- The interface is Russian only, with all strings in `res/values/strings.xml`.
- No `INTERNET` permission. No server, ads, analytics or reminders.
- Personal database: migrations only, `fallbackToDestructiveMigration` is forbidden, Room schemas are exported to `app/schemas`.
- The signing key and passwords never go into the repository.
- Light and dark theme follow the system; text sizes only in `sp`.

## Review Focus

1. Screen rotation or process death in the middle of a line: the place and the unfinished text are kept (Task 8).
2. Pasted text with `\r\n`, non-breaking spaces and tabs: lines are split and compared correctly (Task 2, 9).
3. A query of only quotes, `*` or `-`: does not crash, shows the list of authors (Task 5).
4. A double tap on «Учить» or Enter: no second copy of the poem, no skipped line (Task 4, 8).
5. Copying the library was interrupted on first launch: the next launch copies it again (Task 5).

## Files

```
tools/library/build_library.py, authors.txt, exclude.txt, test_build_library.py
app/src/main/assets/library.db, library.version, corpus-LICENSE.txt
app/src/main/java/app/naizust/
  core/     Words.kt LineCheck.kt Parts.kt Progress.kt Ago.kt
  library/  LibraryFile.kt LibraryRepository.kt
  poems/    PoemsDatabase.kt PoemsRepository.kt Backup.kt
  ui/       NaizustApp.kt Theme.kt
  ui/home|library|reading|writing|edit/   <Name>Screen.kt <Name>ViewModel.kt
  AppContainer.kt NaizustApplication.kt MainActivity.kt
app/src/test/java/app/naizust/...   (same split)
.github/workflows/android.yml
docs/release.md
```

---

### Task 1: A skeleton that builds

**Files:** Create: Gradle wrapper, `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.gitignore`, the manifest, `MainActivity.kt`, `NaizustApplication.kt`, `ui/Theme.kt`; Test: `app/src/test/java/app/naizust/ManifestTest.kt`

**Interfaces:** Produces: `NaizustTheme(content: @Composable () -> Unit)`; a working `./gradlew :app:testDebugUnitTest` command.

- [ ] **Step 1:** Install the Android SDK outside the repository (`/opt/android-sdk`): command-line tools, plus the platform and build-tools for the chosen `compileSdk`. The path goes into `local.properties` (listed in `.gitignore`).
- [ ] **Step 2:** Create the skeleton: a screen with the text «Наизусть» in `NaizustTheme`.
- [ ] **Step 3:** A Robolectric test:

```kotlin
@Test fun `no internet permission and backup is on`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
    assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
    assertTrue(ctx.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
}
```

- [ ] **Step 4:** Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL, `app/build/outputs/apk/debug/app-debug.apk` exists.
- [ ] **Step 5:** Commit `build: Android project skeleton`.

---

### Task 2: Comparison rules and hints

**Files:** Create: `core/Words.kt`, `core/LineCheck.kt`; Test: `core/WordsTest.kt`, `core/LineCheckTest.kt`

**Interfaces:** Produces:

```kotlin
data class Word(val range: IntRange, val normalized: String)   // range — in the original line
fun words(line: String): List<Word>
fun searchForm(text: String): String                           // normalized words joined with spaces
fun writingLines(text: String): List<String>                   // lines with at least one word, trimmed

sealed interface Mark { data class Ok(val text: String); data class Typo(val text: String); data class Wrong(val text: String); data object Missing }  // all : Mark
data class LineCheck(val accepted: Boolean, val marks: List<Mark>)
fun checkLine(expected: String, typed: String): LineCheck
fun hint(expected: String, typed: String): String              // new content of the field
```

A word is a run of letters and digits. Normalization: NFD, remove U+0300 and U+0301, NFC, lower case, `ё`→`е`. Apostrophes are removed inside a word; any hyphen or dash separates words.

- [ ] **Step 1:** Tests:

```kotlin
@Test fun `ignores case punctuation yo stress hyphen and spaces`() {
    assertEquals(listOf("еще", "ты", "дремлешь"), words("Ещё ты дре\u0301млешь,").map { it.normalized })
    assertTrue(checkLine("Кто-то, \u00ABёлка\u00BB!", "кто то\u00A0 елка").accepted)
}
@Test fun `short i survives normalization`() = assertEquals("мой", searchForm("Мой"))
@Test fun `splits pasted text`() =
    assertEquals(listOf("Раз", "Два"), writingLines("Раз\r\n\t\r\n***\r\n\u00A0Два "))

@Test fun `forgives one letter in words of five or more`() {
    val r = checkLine("И мачта гнется и скрыпит...", "и мачта гнется и скрипит")
    assertTrue(r.accepted); assertEquals(Mark.Typo("скрипит"), r.marks[4])
    assertTrue(checkLine("буря", "бура").accepted.not())       // 4 letters
    assertTrue(checkLine("далекой", "делекай").accepted.not()) // two letters
}
@Test fun `marks wrong extra and missing words without revealing`() {
    assertEquals(listOf(Mark.Ok("Белеет"), Mark.Missing, Mark.Ok("одинокой")),
        checkLine("Белеет парус одинокой", "Белеет одинокой").marks)
    assertEquals(listOf(Mark.Ok("Белеет"), Mark.Wrong("мой"), Mark.Ok("парус")),
        checkLine("Белеет парус", "Белеет мой парус").marks)
}
@Test fun `hint opens next word and drops the rest`() {
    val e = "Что ищет он в стране далекой?"
    assertEquals("Что", hint(e, ""))
    assertEquals("Что ищет он", hint(e, "что ищет она в"))
    assertEquals("Что ищет он в стране далекой", hint(e, "что ищет он в стране дал"))
    assertEquals(e, hint(e, "что ищет он в стране далекой"))
}
```

- [ ] **Step 2:** Run: `./gradlew :app:testDebugUnitTest --tests 'app.naizust.core.*'`. Expected: FAIL (the functions do not exist).
- [ ] **Step 3:** Implement. `checkLine` aligns words by edit distance, where `Ok` and `Typo` cost 0. The "5 letters" threshold applies to the original word. In `hint` words match exactly, without forgiving typos.
- [ ] **Step 4:** Same command. Expected: PASS.
- [ ] **Step 5:** Commit `feat: line checking and hints`.

---

### Task 3: Parts, progress, dates

**Files:** Create: `core/Parts.kt`, `core/Progress.kt`, `core/Ago.kt`; Test: tests with the same names

**Interfaces:** Consumes: `writingLines`, `searchForm`. Produces:

```kotlin
const val LONG_POEM_LINES = 16
fun parts(text: String): List<IntRange>                  // indices in writingLines; empty if there are <= 16 lines
data class LineState(val text: String, val clean: Boolean)
fun carryProgress(old: List<LineState>, newText: String): List<LineState>
fun ago(then: Instant, now: Instant, zone: ZoneId): String
fun linesOf(clean: Int, total: Int): String              // «14 из 20 строк»
```

- [ ] **Step 1:** Tests:
  - `parts`: 16 lines → empty; 17 lines without blank ones → `0..7, 8..16` (the remainder of 1 is joined); 20 → `0..7, 8..15, 16..19`; 18 lines in stanzas of 6 separated by a blank line → `0..5, 6..11, 12..17`.
  - `carryProgress`: lines A✓ B✓ C✗ → the text "A, X, B, C" gives ✓ ✗ ✓ ✗; an edit of a comma only keeps ✓; a repeated refrain is matched in order.
  - `ago`: the same calendar day → «сегодня», the previous one → «вчера», 2 → «2 дня назад», 6 → «6 дней назад», 21 → «3 недели назад», 60 → «2 месяца назад», 400 → «1 год назад». Weeks start at 14 days, months (of 30) at 30, years (of 365) at 365.
  - `linesOf(1, 21)` → «1 из 21 строки»; `linesOf(14, 20)` → «14 из 20 строк».
- [ ] **Step 2:** Run and make sure they fail.
- [ ] **Step 3:** Implement. `carryProgress` is the longest common subsequence of lines by `searchForm`.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `feat: parts, progress and dates`.

---

### Task 4: Personal database

**Files:** Create: `poems/PoemsDatabase.kt`, `poems/PoemsRepository.kt`; Test: `poems/PoemsRepositoryTest.kt` (in-memory Room, Robolectric)

**Interfaces:** Consumes: Task 2, 3. Produces:

```kotlin
data class NewPoem(val libraryId: String?, val title: String, val author: String, val year: String?, val text: String)
data class PoemSummary(val id: Long, val title: String, val author: String, val clean: Int, val total: Int, val lastAcceptedAt: Instant?) { val learned: Boolean }
data class Attempt(val lines: IntRange, val current: Int, val currentDirty: Boolean)
data class Poem(val id: Long, val libraryId: String?, val title: String, val author: String, val year: String?, val text: String, val lines: List<LineState>, val attempt: Attempt?)
class PoemsRepository(db: PoemsDatabase, clock: Clock) {
    fun list(): Flow<List<PoemSummary>>
    fun poem(id: Long): Flow<Poem?>
    fun idByLibraryId(libraryId: String): Flow<Long?>
    suspend fun add(poem: NewPoem): Long
    suspend fun edit(id: Long, title: String, author: String, text: String)
    suspend fun delete(id: Long)
    suspend fun startAttempt(id: Long, lines: IntRange)
    suspend fun markDirty(id: Long, line: Int)      // a mistake or a hint
    suspend fun acceptLine(id: Long, line: Int)
}
```

The database file is `naizust.db`. Tables: `poems` (unique index on `libraryId`), `lines` and `attempts` with cascading deletes. A poem has at most one unfinished attempt.

- [ ] **Step 1:** Tests:
  - `add` twice with the same `libraryId` returns the same id and leaves one entry in the list; two own poems with `libraryId = null` are both stored.
  - An empty title is replaced by the first line with "…"; a text without words → `IllegalArgumentException`.
  - List order: never written poems first by date added, then by how long ago the last line was accepted.
  - `acceptLine` without mistakes makes the line clean, moves `current` and updates `lastAcceptedAt`; after the last line `attempt == null`.
  - `markDirty` immediately removes the clean mark from a previously clean line; the next `acceptLine` leaves it not clean.
  - `acceptLine` with a line other than `current` changes nothing.
  - All lines clean → `learned`; then `markDirty` in a new attempt → not `learned`.
  - `edit` keeps progress according to `carryProgress` and removes the unfinished attempt.
  - `delete` removes the lines and the attempt.
- [ ] **Step 2:** Run: `./gradlew :app:testDebugUnitTest --tests 'app.naizust.poems.*'`. Expected: FAIL.
- [ ] **Step 3:** Implement; operations of several steps run in a transaction.
- [ ] **Step 4:** Same command. Expected: PASS; `app/schemas/.../1.json` has appeared.
- [ ] **Step 5:** Commit `feat: personal poems storage`.

---

### Task 5: Library: build and search

**Files:** Create: `tools/library/*`, `assets/library.db`, `assets/library.version`, `assets/corpus-LICENSE.txt`, `library/LibraryFile.kt`, `library/LibraryRepository.kt`; Test: `tools/library/test_build_library.py`, `library/LibraryRepositoryTest.kt`

**Interfaces:** Consumes: `searchForm`. Produces:

```kotlin
data class LibraryAuthor(val name: String, val count: Int)
data class LibraryItem(val id: String, val title: String, val author: String)
data class LibraryPoem(val id: String, val title: String, val author: String, val year: String?, val text: String)
class LibraryRepository(open: suspend () -> SQLiteDatabase) {
    suspend fun authors(): List<LibraryAuthor>
    suspend fun byAuthor(name: String): List<LibraryItem>
    suspend fun search(query: String): List<LibraryItem>     // at most 100
    suspend fun poem(id: String): LibraryPoem?
}
suspend fun openLibrary(context: Context): SQLiteDatabase
```

```sql
CREATE TABLE poems(id TEXT PRIMARY KEY, author TEXT NOT NULL, author_sort TEXT NOT NULL, title TEXT NOT NULL, year TEXT, body TEXT NOT NULL);
CREATE VIRTUAL TABLE poems_fts USING fts4(content="", author, title, body);  -- docid = poems.rowid, values in searchForm
```

FTS4 rather than FTS5: SQLite in old Android versions has no FTS5.

- [ ] **Step 1:** Script tests (pytest) on a small XML:
  - only authors from `authors.txt` remain; «Апполон Григорьев» becomes «Аполлон Григорьев»;
  - lines without letters are removed, `[12]` is cut out, `\x97`→`—`, `\x84`→`„`, `\x94`→`”`, other control characters are removed;
  - a duplicate has the same author and the same first 80 letters; the longest text stays;
  - without a title: the first line without trailing punctuation plus "…";
  - year: `1829`/`1829` → `1829`; `1829`/`1830` → `1829–1830`; empty → NULL;
  - the id is the first 16 characters of the SHA-256 of "author + first 80 letters" and does not depend on the order of the input;
  - `search_form` gives the same results as the `searchForm` examples in Task 2;
  - two runs give byte-identical files.
- [ ] **Step 2:** Run: `python3 -m pytest tools/library -q`. Expected: FAIL.
- [ ] **Step 3:** Write `build_library.py <all.xml> <assets directory>`. `authors.txt` holds the 81 names from the appendix of the design. `author_sort` is the surname, then the first name; set «К. Р.» and «Черубина де Габриак» explicitly (К, Г). `library.version` is the SHA-256 of the database file. The script prints texts shorter than 4 lines.
- [ ] **Step 4:** Build from corpus revision `7a5f70e6a46b4717f7c903671f9a6a917aee6162`. Review the short texts: put fragments and junk into `exclude.txt` by id, keep finished epigrams. Rebuild. Expected: 8,219 texts after filtering by author, 7,700–7,900 in the database.
- [ ] **Step 5:** App tests on the real file:
  - `search("белеет парус одинок")` returns «Парус» by Михаил Лермонтов first; `search("пушкин зимнее утро")` finds «Зимнее утро»; «ещё» and «еще» give the same result;
  - `search("\"*-")` and `search("")` → an empty list, no exception;
  - `authors()` are sorted by surname, the first is Иннокентий Анненский, 81 in total;
  - `openLibrary`: a temporary file left by an interrupted copy is not used and the copy is repeated; when `library.version` changes, the old file is deleted.
- [ ] **Step 6:** Implement. The file lives in `noBackupFilesDir/library-<version>.db` (which keeps it out of the backup); it is copied to a temporary file and renamed. Query: the words of `searchForm`, with `*` added to the last one. Result order: a match at the start of the title, then author and title; when searching by text, poems where the words come in a row go first.
- [ ] **Step 7:** Run pytest and the Gradle tests. Expected: PASS.
- [ ] **Step 8:** Commit `feat: built-in poem library`.

---

### Task 6: Home screen and navigation

**Files:** Create: `AppContainer.kt`, `ui/NaizustApp.kt`, `ui/home/*`; Modify: `MainActivity.kt`, `NaizustApplication.kt`; Test: `ui/home/HomeScreenTest.kt`

**Interfaces:** Consumes: `PoemsRepository.list()`, `ago`, `linesOf`. Produces: routes `Home`, `Library`, `LibraryPoem(id: String)`, `MyPoem(id: Long)`, `Writing(id: Long)`, `Edit(id: Long?)`; `HomeScreen(state, onOpen: (Long) -> Unit, onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit)`. Stateless screens are separate from the ViewModel. Screens that are not ready yet are stubs.

- [ ] **Step 1:** Compose tests on Robolectric: «учу · 14 из 20 строк · 6 дней назад» and «выучено · 3 недели назад» are visible; a never written poem shows «учу · 0 из 12 строк» without a date; an empty list shows «Здесь появятся стихи, которые вы учите» and the buttons «Из библиотеки», «Свой текст»; «Добавить» opens the same two items.
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat: home screen`.

---

### Task 7: Library and reading

**Files:** Create: `ui/library/*`, `ui/reading/*`; Test: `ui/library/LibraryViewModelTest.kt`, `ui/reading/ReadingScreenTest.kt`

**Interfaces:** Consumes: `LibraryRepository`, `PoemsRepository.add/delete/poem/idByLibraryId`, the routes of Task 6.

- [ ] **Step 1:** Tests:
  - without a query: authors; tapping an author shows their poems; the query runs 250 ms after the last letter, and a stale answer does not overwrite a newer one;
  - nothing found → «Ничего не нашлось. Можно добавить свой текст» with a button;
  - reading from the library: the button «Учить», replaced after a tap by «Записать по памяти»;
  - a poem in the personal list: «Записать по памяти», «Удалить»; «Изменить» only when `libraryId == null`;
  - «Удалить» asks «Удалить стихотворение и прогресс?», and cancelling changes nothing.
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat: library and reading screens`.

---

### Task 8: Writing from memory

**Files:** Create: `ui/writing/*`; Test: `ui/writing/WritingViewModelTest.kt`, `ui/writing/WritingScreenTest.kt`

**Interfaces:** Consumes: `checkLine`, `hint`, `words`, `parts`, `PoemsRepository`. Produces:

```kotlin
sealed interface WritingState {
    data class Resume(val line: Int, val total: Int) : WritingState         // resume or start over
    data class ChoosePart(val parts: List<IntRange>, val total: Int) : WritingState
    data class Line(val done: List<DoneLine>, val number: Int, val total: Int, val marks: List<Mark>?) : WritingState
    data class Summary(val clean: Int, val total: Int, val notClean: List<String>) : WritingState
}
data class DoneLine(val text: String, val typos: List<IntRange>, val clean: Boolean)
class WritingViewModel(...) { val state: StateFlow<WritingState>; val input: StateFlow<String>
    fun onInput(text: String); fun submit(); fun hint(); fun resume(); fun restart(); fun choose(lines: IntRange); fun again() }
```

- [ ] **Step 1:** ViewModel tests on «Парус» (12 lines):
  - a correct line → the next one, the field is empty; the accepted line is shown as in the original;
  - an incorrect one → the input stays, `marks` are present, editing the input removes them; the corrected line is accepted but not clean;
  - `hint()` fills the field according to `core.hint` and makes the line not clean;
  - empty input and input of punctuation only are not checked;
  - two `submit()` calls in a row accept one line;
  - one mistake in the whole attempt → `Summary(11, 12, …)`; a clean attempt → `Summary(12, 12, [])` and the poem is `learned`;
  - a new ViewModel with the same `SavedStateHandle` restores the line number and the unfinished text; without it `Resume` is offered;
  - 20 lines → `ChoosePart`; writing the part `8..15` does not touch the other lines.
- [ ] **Step 2:** Screen tests: the header «строка 3 из 12»; «＿» in place of a missing word; word states differ not only by colour (underline, a TalkBack description); the buttons «Подсказать слово», «Ещё раз», «Целиком», «Продолжить», «Начать заново».
- [ ] **Step 3:** Run → FAIL.
- [ ] **Step 4:** Implement. The unfinished text is kept in `SavedStateHandle`. A single-line field, `ImeAction.Next`, `autoCorrectEnabled = false`; that alone does not stop the keyboard from suggesting words, so add `TYPE_TEXT_FLAG_NO_SUGGESTIONS` through `InterceptPlatformTextInput`. The current line is always visible above the keyboard.
- [ ] **Step 5:** Run → PASS.
- [ ] **Step 6:** Commit `feat: write a poem from memory`.

---

### Task 9: Your own text

**Files:** Create: `ui/edit/*`; Test: `ui/edit/EditViewModelTest.kt`

**Interfaces:** Consumes: `PoemsRepository.add/edit/poem`, `writingLines`.

- [ ] **Step 1:** Tests: «Сохранить» is disabled until the text has at least one word; text pasted with `\r\n` is saved with `\n`; without a title the first line is used; editing one line keeps the progress of the others; leaving with changes asks «Выйти без сохранения?», without changes it does not; the fields survive screen recreation.
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement. **Step 4:** Run → PASS.
- [ ] **Step 5:** Commit `feat: add and edit own poems`.

---

### Task 10: Save to a file and load

**Files:** Create: `poems/Backup.kt`; Modify: `poems/PoemsRepository.kt`, `ui/home/*`; Test: `poems/BackupTest.kt`

**Interfaces:** Produces:

```kotlin
@Serializable data class BackupPoem(val libraryId: String?, val title: String, val author: String, val year: String?, val text: String, val addedAt: Long, val lastAcceptedAt: Long?, val cleanLines: List<Int>)
@Serializable data class BackupFile(val format: Int = 1, val poems: List<BackupPoem>)
class BadBackupException : Exception
suspend fun PoemsRepository.exportJson(): String
suspend fun PoemsRepository.importJson(json: String): Int   // number added; BadBackupException if the file is bad
```

- [ ] **Step 1:** Tests: save and load into an empty database → the same poems and progress; load again → 0 and nothing has changed; poems match by `libraryId`, otherwise by the `searchForm` of author, title and text; truncated JSON, `format = 2`, a line number outside the text and an empty text → `BadBackupException`, the database is unchanged.
- [ ] **Step 2:** Run → FAIL.
- [ ] **Step 3:** Implement: check the whole file first, then one transaction. Home screen menu: «Сохранить в файл» (`CreateDocument`, name `naizust-YYYY-MM-DD.json`), «Загрузить из файла» (`OpenDocument`), «О библиотеке» (the source and the Apache 2.0 licence, whose terms require including its text). Messages: «Сохранено», «Добавлено стихов: N», «Не удалось прочитать файл. Ваши стихи не изменились».
- [ ] **Step 4:** Run → PASS. **Step 5:** Commit `feat: save and load poems as a file`.

---

### Task 11: End-to-end check and the installable file

**Files:** Create: `app/src/test/java/app/naizust/EndToEndTest.kt`, `.github/workflows/android.yml`, `docs/release.md`; Modify: `app/build.gradle.kts`, `README.md`

- [ ] **Step 1:** An end-to-end test through `NaizustApp` with the real library: find «Парус», tap «Учить», write it with one mistake → «11 из 12 строк»; write it cleanly → «выучено» on the home screen; recreate the app with the same database → everything is still there.
- [ ] **Step 2:** Sign the release build from the variables `NAIZUST_KEYSTORE`, `NAIZUST_KEYSTORE_PASSWORD`, `NAIZUST_KEY_ALIAS`, `NAIZUST_KEY_PASSWORD`. Without them `assembleRelease` ends with a clear error and does not sign with the debug key. `versionCode` is the GitHub Actions run number.
- [ ] **Step 3:** Workflow: on push, pytest and `testDebugUnitTest`; on a manual run also `assembleRelease`, with the APK attached to the run. The key comes from GitHub secrets, and the temporary file is deleted at the end.
- [ ] **Step 4:** `docs/release.md` in plain language: create a key with `keytool`, make two copies (losing the key means losing updates), add the secrets to GitHub, run the build, install the APK on a phone; a separate section on what is needed before Google Play: checking the list of authors, the same key for Play App Signing, a privacy policy, a closed test.
- [ ] **Step 5:** Run: `python3 -m pytest tools/library -q && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Expected: everything passes, no lint errors.
- [ ] **Step 6:** Commit `build: signed release and end-to-end test`.
- [ ] **Step 7 (the owner, on a phone):** install the release APK; go through the scenario in airplane mode; make sure the keyboard does not suggest words; build again and install over it: poems and progress are still there.

## Out of scope

Publishing on Google Play and the legal check of the list of authors are a separate stage after the trial on a phone.
