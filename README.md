<img src="docs/images/icon.png" width="96" alt="The icon: a black cat reading a book">

# Стихи

An Android app for learning Russian poems by heart («стихи» means "poems"). Find a poem in the built-in library or add your own, then write it from memory with every line checked. Works offline: the app does not even ask for internet access.

![The library with the poem of the day, my poems with the ones to repeat, and two steps of learning: gaps and first letters](docs/images/screens.png)

## What it does

- **Library**: 7,796 poems by 80 authors, with portraits, short biographies, search, and filters by well-known poems and by years. A new poem of the day every day.
- **Learning by steps**: the whole text, then gaps instead of some words, then only the first letters.
- **Writing from memory**: every line is checked at once. Punctuation, letter case and «ё» do not matter, small typos are forgiven, and a hint gives the next word. Long poems can be learned in parts.
- **Repetitions**: a learned poem comes back after a day, a week, a month and then every three months. An evening reminder can be turned on in the settings.
- **Your own**: your own texts, favourite authors and collections of poems.
- **Settings**: light and dark themes, Russian or English interface, text size of poems.
- **No account, no ads**: everything is kept on the phone. Standard Android backup is on, and poems and progress can be saved to a file and loaded back.

Runs on Android 8.0 and newer. It is not on Google Play yet.

- [Design](docs/superpowers/specs/2026-12-27-poetry-app-design.md)
- [How to install it on a phone](docs/release.md)

## Development

Kotlin, Jetpack Compose and Room. The id of the app and the code keep its first name, Naizust ("by heart").

You need JDK 21 and the Android SDK.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The library `app/src/main/assets/library.db` is built from [PoetryCorpus](https://github.com/IlyaGusev/PoetryCorpus) (revision `7a5f70e6a46b4717f7c903671f9a6a917aee6162`):

```bash
python3 -m pytest tools/library && python3 tools/library/build_library.py <PoetryCorpus>/datasets/corpus/all.xml app/src/main/assets
```

Well-known poems are listed in `tools/library/known.txt`: the id of the poem and, for people, its author and title. The list is chosen by hand.

Short biographies of the authors are in `tools/library/bios.txt` (Russian) and `bios-en.txt` (English); they are written for this app.

Portraits `app/src/main/assets/portraits` are cut out of the Wikimedia Commons pictures listed in `tools/library/portraits.tsv` (needs Pillow):

```bash
python3 tools/library/portraits.py <folder for the originals> app/src/main/assets
```
