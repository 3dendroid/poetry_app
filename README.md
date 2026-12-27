# Наизусть

Android-приложение, чтобы учить стихи: найти стихотворение в библиотеке или добавить своё и записать его по памяти с проверкой каждой строки. Работает без интернета.

- [Описание приложения](docs/superpowers/specs/2026-12-27-poetry-app-design.md)
- [Как поставить на телефон](docs/release.md)

## Разработка

Нужны JDK 21 и Android SDK.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Библиотека `app/src/main/assets/library.db` собирается из [PoetryCorpus](https://github.com/IlyaGusev/PoetryCorpus) (версия `7a5f70e6a46b4717f7c903671f9a6a917aee6162`):

```bash
python3 -m pytest tools/library && python3 tools/library/build_library.py <PoetryCorpus>/datasets/corpus/all.xml app/src/main/assets
```
