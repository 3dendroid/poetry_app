# «Наизусть» Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Android-приложение, где стихотворение находят в библиотеке или добавляют сами, а потом записывают по памяти с проверкой каждой строки.

**Architecture:** Один модуль `:app`. Правила (сравнение, подсказка, части, прогресс) — чистый Kotlin без Android в пакете `core`. Библиотека — готовый SQLite-файл из Python-скрипта, только для чтения; стихи пользователя — отдельная база Room. Экраны на Compose, у каждого свой ViewModel, зависимости передаёт `AppContainer` вручную.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room + KSP, kotlinx.serialization, JUnit 4, Robolectric; Python 3 + pytest для библиотеки.

**Spec:** `docs/superpowers/specs/2026-12-27-poetry-app-design.md`

## Global Constraints

- `applicationId` и пакет — `app.naizust`; имя приложения — «Наизусть». Идентификатор больше не менять.
- `minSdk = 26`; `compileSdk` и `targetSdk` — последний стабильный API.
- Версии — последние стабильные, закреплены в `gradle/libs.versions.toml`; без alpha/beta/rc.
- Проверено 2026-12-27: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00, Room 2.8.5, Navigation 2.10.2, Activity 1.13.1, Lifecycle 2.11.1, serialization-json 1.13.0, coroutines 1.11.0, Robolectric 4.18.1, androidx.test core 1.7.0 / ext-junit 1.3.0. Если пара версий несовместима, взять ближайшую младшую стабильную и записать здесь.
- Интерфейс только русский, все строки в `res/values/strings.xml`.
- Разрешения `INTERNET` нет. Нет сервера, рекламы, статистики, напоминаний.
- Личная база: только миграции, `fallbackToDestructiveMigration` запрещён, схемы Room экспортируются в `app/schemas`.
- Ключ подписи и пароли никогда не попадают в репозиторий.
- Светлая и тёмная тема по системе; размеры текста только в `sp`.

## Review Focus

1. Поворот экрана или выгрузка приложения посреди строки: место и недописанный текст сохраняются (Task 8).
2. Вставленный текст с `\r\n`, неразрывными пробелами, табуляцией: строки делятся и сравниваются правильно (Task 2, 9).
3. Запрос из одних кавычек, `*` или `-`: не падает, показывает список авторов (Task 5).
4. Двойное нажатие «Учить» или ввода: нет второй копии стихотворения, строка не перескакивает (Task 4, 8).
5. Копирование библиотеки при первом запуске оборвалось: следующий запуск копирует заново (Task 5).

## Файлы

```
tools/library/build_library.py, authors.txt, exclude.txt, test_build_library.py
app/src/main/assets/library.db, library.version, corpus-LICENSE.txt
app/src/main/java/app/naizust/
  core/     Words.kt LineCheck.kt Parts.kt Progress.kt Ago.kt
  library/  LibraryFile.kt LibraryRepository.kt
  poems/    PoemsDatabase.kt PoemsRepository.kt Backup.kt
  ui/       NaizustApp.kt Theme.kt
  ui/home|library|reading|writing|edit/   <Имя>Screen.kt <Имя>ViewModel.kt
  AppContainer.kt NaizustApplication.kt MainActivity.kt
app/src/test/java/app/naizust/...   (то же деление)
.github/workflows/android.yml
docs/release.md
```

---

### Task 1: Каркас, который собирается

**Files:** Create: Gradle wrapper, `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.gitignore`, манифест, `MainActivity.kt`, `NaizustApplication.kt`, `ui/Theme.kt`; Test: `app/src/test/java/app/naizust/ManifestTest.kt`

**Interfaces:** Produces: `NaizustTheme(content: @Composable () -> Unit)`; рабочая команда `./gradlew :app:testDebugUnitTest`.

- [ ] **Step 1:** Поставить Android SDK вне репозитория (`/opt/android-sdk`): command-line tools, platform и build-tools под выбранный `compileSdk`. Путь — в `local.properties` (в `.gitignore`).
- [ ] **Step 2:** Создать каркас: экран с текстом «Наизусть» в `NaizustTheme`.
- [ ] **Step 3:** Тест на Robolectric:

```kotlin
@Test fun `no internet permission and backup is on`() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
    assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
    assertTrue(ctx.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
}
```

- [ ] **Step 4:** Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL, есть `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] **Step 5:** Commit `build: Android project skeleton`.

---

### Task 2: Правила сравнения и подсказка

**Files:** Create: `core/Words.kt`, `core/LineCheck.kt`; Test: `core/WordsTest.kt`, `core/LineCheckTest.kt`

**Interfaces:** Produces:

```kotlin
data class Word(val range: IntRange, val normalized: String)   // range — в исходной строке
fun words(line: String): List<Word>
fun searchForm(text: String): String                           // нормализованные слова через пробел
fun writingLines(text: String): List<String>                   // строки, где есть хотя бы одно слово, без крайних пробелов

sealed interface Mark { data class Ok(val text: String); data class Typo(val text: String); data class Wrong(val text: String); data object Missing }  // все : Mark
data class LineCheck(val accepted: Boolean, val marks: List<Mark>)
fun checkLine(expected: String, typed: String): LineCheck
fun hint(expected: String, typed: String): String              // новое содержимое поля
```

Слово — подряд идущие буквы и цифры. Нормализация: NFD, убрать U+0300 и U+0301, NFC, нижний регистр, `ё`→`е`. Апострофы удаляются внутри слова, любой дефис и тире разделяют слова.

- [ ] **Step 1:** Тесты:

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
    assertTrue(checkLine("буря", "бура").accepted.not())       // 4 буквы
    assertTrue(checkLine("далекой", "делекай").accepted.not()) // две буквы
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

- [ ] **Step 2:** Run: `./gradlew :app:testDebugUnitTest --tests 'app.naizust.core.*'`. Expected: FAIL (нет функций).
- [ ] **Step 3:** Реализовать. `checkLine` — выравнивание слов по редакционному расстоянию, где `Ok` и `Typo` стоят 0. Порог «5 букв» — по слову оригинала. В `hint` совпадение слов точное, без прощения опечаток.
- [ ] **Step 4:** Та же команда. Expected: PASS.
- [ ] **Step 5:** Commit `feat: line checking and hints`.

---

### Task 3: Части, прогресс, даты

**Files:** Create: `core/Parts.kt`, `core/Progress.kt`, `core/Ago.kt`; Test: одноимённые тесты

**Interfaces:** Consumes: `writingLines`, `searchForm`. Produces:

```kotlin
const val LONG_POEM_LINES = 16
fun parts(text: String): List<IntRange>                  // индексы в writingLines; пусто, если строк <= 16
data class LineState(val text: String, val clean: Boolean)
fun carryProgress(old: List<LineState>, newText: String): List<LineState>
fun ago(then: Instant, now: Instant, zone: ZoneId): String
fun linesOf(clean: Int, total: Int): String              // «14 из 20 строк»
```

- [ ] **Step 1:** Тесты:
  - `parts`: 16 строк → пусто; 17 строк без пустых → `0..7, 8..16` (остаток 1 присоединён); 20 → `0..7, 8..15, 16..19`; 18 строк строфами по 6 через пустую строку → `0..5, 6..11, 12..17`.
  - `carryProgress`: строки A✓ B✓ C✗ → текст «A, X, B, C» даёт ✓ ✗ ✓ ✗; правка только запятой сохраняет ✓; повторяющийся припев сопоставляется по порядку.
  - `ago`: тот же календарный день → «сегодня», предыдущий → «вчера», 2 → «2 дня назад», 6 → «6 дней назад», 21 → «3 недели назад», 60 → «2 месяца назад», 400 → «1 год назад». Недели с 14 дней, месяцы (по 30) с 30, годы (по 365) с 365.
  - `linesOf(1, 21)` → «1 из 21 строки»; `linesOf(14, 20)` → «14 из 20 строк».
- [ ] **Step 2:** Запустить, убедиться, что падают.
- [ ] **Step 3:** Реализовать. `carryProgress` — наибольшая общая подпоследовательность строк по `searchForm`.
- [ ] **Step 4:** Запустить. Expected: PASS.
- [ ] **Step 5:** Commit `feat: parts, progress and dates`.

---

### Task 4: Личная база

**Files:** Create: `poems/PoemsDatabase.kt`, `poems/PoemsRepository.kt`; Test: `poems/PoemsRepositoryTest.kt` (Room в памяти, Robolectric)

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
    suspend fun markDirty(id: Long, line: Int)      // ошибка или подсказка
    suspend fun acceptLine(id: Long, line: Int)
}
```

Файл базы `naizust.db`. Таблицы `poems` (уникальный индекс по `libraryId`), `lines` и `attempts` с каскадным удалением. Незавершённая запись у стихотворения одна.

- [ ] **Step 1:** Тесты:
  - `add` дважды с одним `libraryId` возвращает один и тот же id, в списке одна запись; два своих стихотворения с `libraryId = null` хранятся оба.
  - Пустое название заменяется первой строкой с «…»; текст без слов → `IllegalArgumentException`.
  - Порядок списка: сначала ни разу не записанные по дате добавления, потом по давности последней принятой строки.
  - `acceptLine` без ошибок делает строку чистой, сдвигает `current`, обновляет `lastAcceptedAt`; после последней строки `attempt == null`.
  - `markDirty` сразу снимает «чистая» с ранее чистой строки; следующий `acceptLine` оставляет её нечистой.
  - `acceptLine` со строкой, не равной `current`, ничего не меняет.
  - Все строки чистые → `learned`; потом `markDirty` в новой записи → не `learned`.
  - `edit` сохраняет прогресс по `carryProgress` и удаляет незавершённую запись.
  - `delete` удаляет строки и запись.
- [ ] **Step 2:** Run: `./gradlew :app:testDebugUnitTest --tests 'app.naizust.poems.*'`. Expected: FAIL.
- [ ] **Step 3:** Реализовать; операции из нескольких шагов — в транзакции.
- [ ] **Step 4:** Та же команда. Expected: PASS; появился `app/schemas/.../1.json`.
- [ ] **Step 5:** Commit `feat: personal poems storage`.

---

### Task 5: Библиотека — сборка и поиск

**Files:** Create: `tools/library/*`, `assets/library.db`, `assets/library.version`, `assets/corpus-LICENSE.txt`, `library/LibraryFile.kt`, `library/LibraryRepository.kt`; Test: `tools/library/test_build_library.py`, `library/LibraryRepositoryTest.kt`

**Interfaces:** Consumes: `searchForm`. Produces:

```kotlin
data class LibraryAuthor(val name: String, val count: Int)
data class LibraryItem(val id: String, val title: String, val author: String)
data class LibraryPoem(val id: String, val title: String, val author: String, val year: String?, val text: String)
class LibraryRepository(open: suspend () -> SQLiteDatabase) {
    suspend fun authors(): List<LibraryAuthor>
    suspend fun byAuthor(name: String): List<LibraryItem>
    suspend fun search(query: String): List<LibraryItem>     // не больше 100
    suspend fun poem(id: String): LibraryPoem?
}
suspend fun openLibrary(context: Context): SQLiteDatabase
```

```sql
CREATE TABLE poems(id TEXT PRIMARY KEY, author TEXT NOT NULL, author_sort TEXT NOT NULL, title TEXT NOT NULL, year TEXT, body TEXT NOT NULL);
CREATE VIRTUAL TABLE poems_fts USING fts4(content="", author, title, body);  -- docid = poems.rowid, значения в searchForm
```

FTS4, а не FTS5: в SQLite старых версий Android FTS5 нет.

- [ ] **Step 1:** Тесты скрипта (pytest) на маленьком XML:
  - остаются только авторы из `authors.txt`; «Апполон Григорьев» становится «Аполлон Григорьев»;
  - строки без букв удаляются, `[12]` вырезается, `\x97`→`—`, `\x84`→`„`, `\x94`→`”`, прочие управляющие символы удаляются;
  - дубль — тот же автор и те же первые 80 букв; остаётся самый длинный текст;
  - без названия — первая строка без конечной пунктуации плюс «…»;
  - год: `1829`/`1829` → `1829`; `1829`/`1830` → `1829–1830`; пусто → NULL;
  - id — первые 16 знаков SHA-256 от «автор + первые 80 букв», не зависит от порядка входных данных;
  - `search_form` даёт те же результаты, что примеры `searchForm` из Task 2;
  - два запуска дают побайтно одинаковый файл.
- [ ] **Step 2:** Run: `python3 -m pytest tools/library -q`. Expected: FAIL.
- [ ] **Step 3:** Написать `build_library.py <all.xml> <каталог assets>`. `authors.txt` — 81 имя из приложения к описанию. `author_sort` — фамилия, затем имя; «К. Р.» и «Черубина де Габриак» задать явно (К, Г). `library.version` — SHA-256 файла базы. Скрипт печатает тексты короче 4 строк.
- [ ] **Step 4:** Собрать из корпуса версии `7a5f70e6a46b4717f7c903671f9a6a917aee6162`. Просмотреть короткие тексты: обрывки и мусор внести в `exclude.txt` по id, законченные эпиграммы оставить. Пересобрать. Expected: после отбора авторов 8 219 текстов, в базе 7 700–7 900.
- [ ] **Step 5:** Тесты приложения на настоящем файле:
  - `search("белеет парус одинок")` первым даёт «Парус», Михаил Лермонтов; `search("пушкин зимнее утро")` находит «Зимнее утро»; «ещё» и «еще» дают одинаковый результат;
  - `search("\"*-")` и `search("")` → пустой список, без исключения;
  - `authors()` отсортированы по фамилии, первый — Иннокентий Анненский, всего 81;
  - `openLibrary`: оставленный временный файл от прерванного копирования не используется, копирование повторяется; при смене `library.version` старый файл удаляется.
- [ ] **Step 6:** Реализовать. Файл лежит в `noBackupFilesDir/library-<версия>.db` (так он не попадает в резервную копию), копируется во временный файл и переименовывается. Запрос: слова `searchForm`, к последнему добавить `*`. Порядок выдачи: совпадение с началом названия, затем автор и название; при поиске по тексту, когда слова идут подряд, такие стихи первыми.
- [ ] **Step 7:** Запустить pytest и Gradle-тесты. Expected: PASS.
- [ ] **Step 8:** Commit `feat: built-in poem library`.

---

### Task 6: Главный экран и переходы

**Files:** Create: `AppContainer.kt`, `ui/NaizustApp.kt`, `ui/home/*`; Modify: `MainActivity.kt`, `NaizustApplication.kt`; Test: `ui/home/HomeScreenTest.kt`

**Interfaces:** Consumes: `PoemsRepository.list()`, `ago`, `linesOf`. Produces: маршруты `Home`, `Library`, `LibraryPoem(id: String)`, `MyPoem(id: Long)`, `Writing(id: Long)`, `Edit(id: Long?)`; `HomeScreen(state, onOpen: (Long) -> Unit, onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit)`. Экраны без состояния отделены от ViewModel. Вместо ещё не готовых экранов — заглушки.

- [ ] **Step 1:** Compose-тесты на Robolectric: видно «учу · 14 из 20 строк · 6 дней назад» и «выучено · 3 недели назад»; ни разу не записанное — «учу · 0 из 12 строк» без даты; пустой список показывает «Здесь появятся стихи, которые вы учите» и кнопки «Из библиотеки», «Свой текст»; «Добавить» открывает те же два пункта.
- [ ] **Step 2:** Запустить → FAIL. **Step 3:** Реализовать. **Step 4:** Запустить → PASS.
- [ ] **Step 5:** Commit `feat: home screen`.

---

### Task 7: Библиотека и чтение

**Files:** Create: `ui/library/*`, `ui/reading/*`; Test: `ui/library/LibraryViewModelTest.kt`, `ui/reading/ReadingScreenTest.kt`

**Interfaces:** Consumes: `LibraryRepository`, `PoemsRepository.add/delete/poem/idByLibraryId`, маршруты Task 6.

- [ ] **Step 1:** Тесты:
  - без запроса — авторы; нажатие на автора — его стихи; запрос ищет через 250 мс после последней буквы, устаревший ответ не затирает новый;
  - ничего не найдено → «Ничего не нашлось. Можно добавить свой текст» с кнопкой;
  - чтение из библиотеки: кнопка «Учить», после нажатия вместо неё «Записать по памяти»;
  - своё стихотворение: «Записать по памяти», «Удалить»; «Изменить» только при `libraryId == null`;
  - «Удалить» спрашивает «Удалить стихотворение и прогресс?», отмена ничего не меняет.
- [ ] **Step 2:** Запустить → FAIL. **Step 3:** Реализовать. **Step 4:** Запустить → PASS.
- [ ] **Step 5:** Commit `feat: library and reading screens`.

---

### Task 8: Запись по памяти

**Files:** Create: `ui/writing/*`; Test: `ui/writing/WritingViewModelTest.kt`, `ui/writing/WritingScreenTest.kt`

**Interfaces:** Consumes: `checkLine`, `hint`, `words`, `parts`, `PoemsRepository`. Produces:

```kotlin
sealed interface WritingState {
    data class Resume(val line: Int, val total: Int) : WritingState         // продолжить или заново
    data class ChoosePart(val parts: List<IntRange>, val total: Int) : WritingState
    data class Line(val done: List<DoneLine>, val number: Int, val total: Int, val marks: List<Mark>?) : WritingState
    data class Summary(val clean: Int, val total: Int, val notClean: List<String>) : WritingState
}
data class DoneLine(val text: String, val typos: List<IntRange>, val clean: Boolean)
class WritingViewModel(...) { val state: StateFlow<WritingState>; val input: StateFlow<String>
    fun onInput(text: String); fun submit(); fun hint(); fun resume(); fun restart(); fun choose(lines: IntRange); fun again() }
```

- [ ] **Step 1:** Тесты ViewModel на «Парусе» (12 строк):
  - верная строка → следующая, поле пустое; принятая строка показана как в оригинале;
  - неверная → ввод остаётся, есть `marks`, правка ввода их убирает; исправленная строка принята, но не чистая;
  - `hint()` заполняет поле по `core.hint` и делает строку нечистой;
  - пустой ввод и ввод из одних знаков не проверяются;
  - два `submit()` подряд принимают одну строку;
  - одна ошибка за всю запись → `Summary(11, 12, …)`; чистая запись → `Summary(12, 12, [])`, стихотворение `learned`;
  - новый ViewModel с тем же `SavedStateHandle` восстанавливает номер строки и недописанный текст; без него предлагает `Resume`;
  - 20 строк → `ChoosePart`; запись части `8..15` не трогает остальные строки.
- [ ] **Step 2:** Тесты экрана: заголовок «строка 3 из 12»; на месте пропущенного слова «＿»; состояния слов различимы не только цветом (подчёркивание, описание для TalkBack); кнопки «Подсказать слово», «Ещё раз», «Целиком», «Продолжить», «Начать заново».
- [ ] **Step 3:** Запустить → FAIL.
- [ ] **Step 4:** Реализовать. Недописанный текст — в `SavedStateHandle`. Поле в одну строку, `ImeAction.Next`, `autoCorrectEnabled = false`; одного этого мало, чтобы клавиатура не подсказывала слова, поэтому добавить `TYPE_TEXT_FLAG_NO_SUGGESTIONS` через `InterceptPlatformTextInput`. Текущая строка всегда видна над клавиатурой.
- [ ] **Step 5:** Запустить → PASS.
- [ ] **Step 6:** Commit `feat: write a poem from memory`.

---

### Task 9: Свой текст

**Files:** Create: `ui/edit/*`; Test: `ui/edit/EditViewModelTest.kt`

**Interfaces:** Consumes: `PoemsRepository.add/edit/poem`, `writingLines`.

- [ ] **Step 1:** Тесты: «Сохранить» недоступно, пока в тексте нет ни одного слова; вставка с `\r\n` сохраняется с `\n`; без названия берётся первая строка; правка одной строки сохраняет прогресс остальных; выход с изменениями спрашивает «Выйти без сохранения?», без изменений — нет; поля переживают пересоздание экрана.
- [ ] **Step 2:** Запустить → FAIL. **Step 3:** Реализовать. **Step 4:** Запустить → PASS.
- [ ] **Step 5:** Commit `feat: add and edit own poems`.

---

### Task 10: Сохранить в файл и загрузить

**Files:** Create: `poems/Backup.kt`; Modify: `poems/PoemsRepository.kt`, `ui/home/*`; Test: `poems/BackupTest.kt`

**Interfaces:** Produces:

```kotlin
@Serializable data class BackupPoem(val libraryId: String?, val title: String, val author: String, val year: String?, val text: String, val addedAt: Long, val lastAcceptedAt: Long?, val cleanLines: List<Int>)
@Serializable data class BackupFile(val format: Int = 1, val poems: List<BackupPoem>)
class BadBackupException : Exception
suspend fun PoemsRepository.exportJson(): String
suspend fun PoemsRepository.importJson(json: String): Int   // сколько добавлено; BadBackupException, если файл негоден
```

- [ ] **Step 1:** Тесты: сохранить и загрузить в пустую базу → те же стихи и прогресс; загрузить ещё раз → 0, ничего не изменилось; совпадение — по `libraryId`, иначе по `searchForm` автора, названия и текста; обрезанный JSON, `format = 2`, номер строки вне текста и пустой текст → `BadBackupException`, база не изменилась.
- [ ] **Step 2:** Запустить → FAIL.
- [ ] **Step 3:** Реализовать: сначала проверить весь файл, потом одна транзакция. Меню главного экрана: «Сохранить в файл» (`CreateDocument`, имя `naizust-ГГГГ-ММ-ДД.json`), «Загрузить из файла» (`OpenDocument`), «О библиотеке» (источник и лицензия Apache 2.0: её условия требуют приложить текст). Сообщения: «Сохранено», «Добавлено стихов: N», «Не удалось прочитать файл. Ваши стихи не изменились».
- [ ] **Step 4:** Запустить → PASS. **Step 5:** Commit `feat: save and load poems as a file`.

---

### Task 11: Сквозная проверка и установочный файл

**Files:** Create: `app/src/test/java/app/naizust/EndToEndTest.kt`, `.github/workflows/android.yml`, `docs/release.md`; Modify: `app/build.gradle.kts`, `README.md`

- [ ] **Step 1:** Сквозной тест через `NaizustApp` с настоящей библиотекой: найти «Парус», «Учить», записать с одной ошибкой → «11 из 12 строк»; записать чисто → на главном «выучено»; пересоздать приложение с той же базой → всё на месте.
- [ ] **Step 2:** Подпись release-сборки из переменных `NAIZUST_KEYSTORE`, `NAIZUST_KEYSTORE_PASSWORD`, `NAIZUST_KEY_ALIAS`, `NAIZUST_KEY_PASSWORD`. Без них `assembleRelease` завершается понятной ошибкой и не подписывает отладочным ключом. `versionCode` — номер запуска GitHub Actions.
- [ ] **Step 3:** Workflow: на push — pytest и `testDebugUnitTest`; вручную — ещё `assembleRelease`, APK прикладывается к запуску. Ключ берётся из секретов GitHub, временный файл удаляется в конце.
- [ ] **Step 4:** `docs/release.md` простым языком: создать ключ через `keytool`, сделать две копии (потеря ключа — потеря обновлений), внести секреты в GitHub, запустить сборку, поставить APK на телефон; отдельный раздел — что нужно до Google Play: сверка списка авторов, тот же ключ для Play App Signing, политика конфиденциальности, закрытый тест.
- [ ] **Step 5:** Run: `python3 -m pytest tools/library -q && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Expected: всё проходит, ошибок lint нет.
- [ ] **Step 6:** Commit `build: signed release and end-to-end test`.
- [ ] **Step 7 (заказчик, на телефоне):** поставить release-APK; пройти сценарий в режиме «в самолёте»; убедиться, что клавиатура не подсказывает слова; собрать ещё раз и поставить поверх — стихи и прогресс на месте.

## Не входит в план

Публикация в Google Play и юридическая сверка списка авторов — отдельный этап после пробы на телефоне.
