# Poem memorisation app: design

**[my call]** marks a choice made by Claude rather than the owner. Any such choice can be changed.

The app interface is in Russian by default, with English in the settings; the screens below are shown in English translation.

## Why

The owner used an app called «Стихи играючи»: they found a poem in a ready-made database, added it to their own list and wrote it from memory. They want their own app with the same flow, first of all for themselves and then for publishing on Google Play.

Success: the owner learns poems in this app instead of the old one, and the app can go to the store without being reworked.

## Goals

1. Find a poem in the built-in library or add your own text.
2. Write it from memory with a check after every line.
3. See what is learned, what is not, and what has not been revisited for a long time.

## Non-goals

- iPhone, a server, sign-up, ads, payments, analytics.
- Voice input, a word-shuffling game.
- An interface in languages other than Russian and English.

## What counts as failure

- Added poems or progress are lost after an app update.
- Something does not work without the internet.
- A correctly recalled line is rejected because of a comma, letter case or «ё».

## Screens

### 1. My poems (home)

```
My poems                                  ⋮
Collections                        + Create
[ About winter ] [ About love ] [ Summer ] →
Learning
┌─────────────────────────────────────────┐
│ [portrait] Winter Morning               │
│            Pushkin                      │
│            ▬▬▬▬▬▬▬▬▬▬▬▭▭▭▭▭             │
│            learning · 14 of 20 lines    │
└─────────────────────────────────────────┘
                                  [+ Add]
───────────────────────────────────────────
      Library              [My poems]
```

- The two main screens, "Library" and "My poems", are tabs of a bar at the bottom.
- The app always opens "Library", and back from "My poems" leads there.
- Collections are a row of cards above the poems that scrolls sideways; without collections there is only the "Create" button.

- Poems that have not been written for the longest time come first. Those never written come before all others, by date added. **[my call]**
- "Time to repeat" stands above "Learning" and holds the learned poems whose day has come: a day after a poem is learned, then a week, a month and every three months after each repetition. A poem is repeated when all its lines have been written since that day, in one go or in parts. Writing it earlier changes nothing. A mistake returns the poem to "Learning", and after it is learned again the pauses start over. Poems learned before this feature are due the day after they were last written. **[my call]**
- The "Add" button is always visible over the list and offers two options: from the library or your own text.
- An empty list shows a short explanation and the same two buttons.
- Deleting is done from the reading screen, with a confirmation: the progress is deleted together with the poem.

### 2. Library

- With no query: tiles of authors by surname, with a portrait and years of life; an author opens a page with their poems by title. Initials replace a missing portrait. The heart on the author's page makes the author a favourite; favourites are shown above all authors.
- "Poem of the day" is a card above the authors: one of the well-known poems from `known.txt`. It depends only on the date, and none comes twice before all the others.
- One search field: author and title. Texts are searched only when titles and authors give nothing, so that a poem can still be found by its first line. Case and «ё/е» do not matter; the last word is matched by its beginning.
- The author's page shows a short biography: three lines, the rest opens with a button. The biographies are written for the app in Russian and English (`tools/library/bios.txt`, `bios-en.txt`) and follow the language of the interface.
- The author's page has its own search (poems found by title go first, then those found by text, so typing on only narrows the results; the portrait and the biography are hidden while the keyboard is open or something is typed, so the field does not move) and two filters that work together with it. "Well-known" leaves the poems listed in `tools/library/known.txt`: a list chosen by hand, because there is no open data on how popular each poem is; authors without such poems do not get the filter. "Years" leaves the poems of one decade in order of date, or the poems without a date (about one in seven). A poem written over several years belongs to each of its decades. The year is shown under the title.
- If a poem has no title, its first line with an ellipsis is shown instead.
- A result opens the reading screen with a "Learn" button. If the poem is already in the list, the button is "Write from memory".

### 3. Reading

- Full text, author, title, and year if known. "Add to collection" opens the list of collections with check boxes; a new one can be created there.
- For poems in your list: "Write from memory", "Delete", and for your own texts also "Edit".
- Steps between reading and writing, also for poems in your list: the whole text, gaps instead of every third word, only the first letters. A tap on a line shows it, another one hides it again. Nothing is checked or saved here: a line becomes clean only when written from memory.

### Collections

- A collection has a unique name and any poems, from the library or your own; a poem can be in several. Taking a library poem into "My poems" or out of it does not change collections; deleting your own text removes it from them.
- They live on the "My poems" screen, but their poems are not added to the ones being learned.
- A card shows up to three portraits of the authors, the number of poems and how many are learned: those in "My poems" with all lines clean.
- A collection can be renamed and deleted; the poems and progress stay.
- Favourites and collections are saved to the file too. Loading joins collections with the same name; files from before collections still load.

### 4. Writing from memory

```
The Sail                       line 3 of 12
───────────────────────────────────────────
✓ Белеет парус одинокой
✓ В тумане моря голубом!..

Что ищет он в стране дал|
‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾‾

               [Hint a word]
```

- The user types a line and presses Enter on the keyboard. The whole line is checked. The current line is larger than the written ones, which are dimmed; a long one is wrapped.
- **Correct:** the line is shown as in the original and the cursor moves to the next one.
- **Incorrect:** the input stays, wrong and extra words are highlighted right in it, and missing ones are shown as gaps. The correct text is not revealed. The line can be fixed and checked again.
- **"Hint a word"** corrects the first mistake: puts the right word in place of a wrong or missing one, or drops an extra one. The rest of the input stays, the new word is lit for a moment. Pressing it repeatedly can reveal the whole line. **[my call]**
- A line is **clean** if it was accepted on the first check and without hints.
- Empty input is not checked. Blank lines of the original are skipped automatically and not counted.
- Keyboard autocorrection and suggestions are turned off in the field. Gboard ignores the usual request, so the field poses as a visible password.
- An interrupted attempt is saved and can be resumed from the same line or started over.
- At the end there is a summary: how many lines are clean, which are not, and an "Again" button. A card slides up with the days of practice of the last week and the number of days in a row.

**Comparing lines [my call]**

- Words are compared. Case, punctuation, extra spaces, «ё/е» and stress marks do not matter. A hyphen equals a space.
- A typo is forgiven: a word of 5 or more letters may have one extra, missing or different letter. The word is marked, but the line stays clean.
- The same rule covers old forms and endings: «скрипит» is accepted for «скрыпит», the word is marked, and the line shows the original. No dictionary is needed to tell typos from other words. Words shorter than 5 letters and bigger differences need an exact match.

**Long poems [my call]**

- If a poem has more than 16 lines, the user is asked before writing whether to take the whole poem or a part.
- Parts are split at the blank lines of the text. If there are none, as in the whole library, every 8 lines make a part. A remainder shorter than 4 lines joins the last part.

**Progress**

- Every line stores the result of its last check: clean or not. "14 of 20 lines" is the number of clean lines.
- A poem is **learned** when all its lines are clean. After a later mistake the line stops being clean and the poem goes back to "learning".
- "6 days ago" is the time of the last accepted line.
- A day with at least one accepted line is a day of practice. Missed days are not commented on. The days are saved to the file too.

### 5. Adding and editing your own text

- Fields: text (required, at least one line with letters), title, author. Without a title, the first line is used.
- Editing keeps the progress of lines that have not changed; the others count as not learned. An unfinished attempt is dropped.
- Leaving with unsaved text requires a confirmation.

## Data

- **The library** is a ready-made read-only database inside the app. It is updated together with the app.
- **My poems** is a separate database on the phone. Adding from the library copies the text, so a library update neither changes nor deletes the user's poems.
- The structure of the personal database is changed only through migrations; resetting it on update is forbidden.
- Standard Android backup is on for the personal database; the library database is excluded from it.
- The home screen menu has "Save to a file" and "Load from a file": poems and progress in one file. Loading adds the missing poems and leaves the existing ones alone. A damaged file changes nothing and gives a clear message.
- The app does not request internet access. It asks to show notifications only when the reminder is turned on.

## The library: source and preparation

The source is [IlyaGusev/PoetryCorpus](https://github.com/IlyaGusev/PoetryCorpus), file `datasets/corpus/all.xml`, revision `7a5f70e6a46b4717f7c903671f9a6a917aee6162`: 16,694 texts, 195 authors, with the corpus itself under Apache 2.0.

The database is built by a separate repeatable script:

1. Keep only the authors listed in the appendix. The preliminary list has 80 authors. They died before 1950; posthumously rehabilitated authors (such as Mandelstam, Gumilyov, Klyuev and Kharms) and translated authors are excluded. So is Eduard Bagritsky: there is no free portrait of him, and one tile without a portrait spoils the page.
2. Merge «Апполон Григорьев» into «Аполлон Григорьев».
3. Remove duplicates: about 365 texts with the same author and beginning.
4. Remove lines without letters ("* * *", numbers), footnote numbers in square brackets, and control characters. Review texts shorter than 4 lines (about 40) by hand.
5. 464 texts have no title: use the first line. Titles typed in capitals become ordinary ones, with names, Roman numbers and initials kept.

Known limitations: the source has lost the division into stanzas; "Eugene Onegin" and the "By the curved seashore" excerpt are missing and can be added by hand; the texts may contain mistakes.

**Before publishing**, the list of authors is checked separately: dates of death, posthumously published texts (their term counts from publication, which concerns Tsvetaeva and Voloshin, for example) and the rules of the countries where the app will be available. Doubtful authors are removed from the public version. This is not legal advice. The preliminary list is enough for a personal build.

Portraits come from Wikimedia Commons (`tools/library/portraits.tsv` lists the files, licences and artists) and are shipped inside the app; the "About the library" screen credits them.

## Settings

The menu opens the settings: the theme (same as the phone, light, dark) and the language (Russian, English). Russian is the default on every phone, because the poems are Russian. Poems and authors' names are never translated.

The text size of poems (small, normal, large, very large) is applied on top of the text size of the phone when reading, writing and editing.

The reminder is off until the owner turns it on: about 18:00 every day, one notification if there is something to repeat, none otherwise. It opens "My poems". The phone may delay it to save the battery. **[my call]**

## Look

A book: paper and burgundy in the light theme, lamplight and amber in the dark one; titles and poems in the Literata typeface. The rest of a poem line that does not fit is indented, not to look like a new line. Moving between screens takes 0.1 s; with the back gesture the page follows the finger.

- The icon is Pushkin's learned cat reading a book, on burgundy (chosen by the owner), with a separate one-colour drawing for themed icons.
- Buttons: the main action of a screen is filled, all others are outlined (`SecondaryButton`), deleting is red. Bare text is never a button.
- Contrast is at least 4.5:1 for text and 3:1 for borders of buttons and fields. The result of a line is read out by the screen reader by itself.

## Approaches

| Approach | For | Against |
|---|---|---|
| **1. Kotlin + Jetpack Compose with the library inside (chosen)** | works offline, no server, the standard path for Android | Android only; the library is updated together with the app |
| 2. Flutter, Android and iPhone | one codebase for two platforms | a heavier app, no benefit without iPhone |
| 3. An app with a server | new poems without updates, sync | sign-up, costs, worse offline |

The owner chose "Android only", which is the first option.

## Constraints and release order

- Android 8.0 and newer; the target version is the one Google Play requires at release time. **[my call]**
- Light and dark theme following the phone setting, large readable text, support for the system font size. **[my call]**
- The working name is «Наизусть» and the identifier is `app.naizust`. **[my call]** The name can change but the identifier cannot: with another identifier it would be a new app without the old data. The owner confirms it together with this design.
- First comes an APK that the owner installs on their phone and tries. Publishing on Google Play is a separate stage after that.
- The Google Play version must install over the trial one and keep the poems. So a permanent signing key is created before the first APK, is kept by the owner (not in the repository), and signs every build, including Play App Signing.
- Publishing will need a developer account, a privacy policy and probably a closed test.

## Verification

- Cover with automated tests: line comparison, hints, splitting into parts, the "learned" status, editing a text while keeping progress, saving and loading a file, building the library.
- End-to-end scenario: find «Парус», add it, write it with one mistake, see "11 of 12", write it cleanly, see "learned", restart, and everything is still there.
- On the owner's phone: airplane mode, and an update over the old version without losing poems.

## Left to the builder

Internal code structure, libraries, the format of the saved file, the way search works, colours and fonts within the standard Android look, the automated build.

## Appendix: preliminary list of authors (80)

Names are spelled as in the corpus. The list was compiled from memory; check the dates of death before publishing.

Иннокентий Анненский, Алексей Апухтин, Юргис Балтрушайтис, Константин Бальмонт, Евгений Баратынский, Константин Батюшков, Андрей Белый, Александр Бестужев, Александр Блок, Валерий Брюсов, Дмитрий Веневитинов, Максимилиан Волошин, Петр Вяземский, Черубина де Габриак, Зинаида Гиппиус, Федор Глинка, Максим Горький, Евгений Гребенка, Александр Грибоедов, Аполлон Григорьев, Елена Гуро, Денис Давыдов, Антон Дельвиг, Гаврила Державин, Сергей Дуров, Сергей Есенин, Алексей Жемчужников, Василий Жуковский, Вячеслав Иванов, Василий Капнист, Николай Карамзин, Иван Козлов, Алексей Кольцов, Иван Крылов, Михаил Кузмин, Вильгельм Кюхельбекер, Михаил Лермонтов, Михаил Ломоносов, Мирра Лохвицкая, Аполлон Майков, Владимир Маяковский, Лев Мей, Дмитрий Мережковский, Иван Мятлев, Семен Надсон, Николай Некрасов, Иван Никитин, Николай Огарев, Александр Одоевский, Каролина Павлова, София Парнок, Алексей Плещеев, Александр Полежаев, Яков Полонский, Борис Поплавский, Козьма Прутков, Александр Пушкин, К. Р., Александр Радищев, Владимир Раевский, Николай Рерих, Алексей Ржевский, Евдокия Ростопчина, Кондратий Рылеев, Игорь Северянин, Константин Случевский, Владимир Соловьев, Федор Сологуб, Александр Сумароков, Алексей Толстой, Василий Тредиаковский, Иван Тургенев, Федор Тютчев, Афанасий Фет, Константин Фофанов, Велимир Хлебников, Владислав Ходасевич, Марина Цветаева, Саша Черный, Николай Языков.
