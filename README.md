# Naizust

An Android app for learning Russian poems by heart («наизусть» means "by heart"). Find a poem in the built-in library or add your own, then write it from memory with every line checked. Works offline. The app interface is in Russian.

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
