# Стихи

An Android app for learning Russian poems by heart («стихи» means "poems"). The id of the app and the code keep its first name, Naizust ("by heart"). Find a poem in the built-in library or add your own, then write it from memory with every line checked. Works offline. The app interface is in Russian or English.

- [Design](docs/superpowers/specs/2026-12-27-poetry-app-design.md)
- [How to install it on a phone](docs/release.md)

## Development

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
