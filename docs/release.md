# How to get the app onto a phone

## 1. Create a signing key (once)

The key proves to the phone that an update comes from you. **If you lose it, you can no longer update the installed app.** Do not send it to anyone and do not put it in the repository.

Install Java on your computer (for example, [Temurin](https://adoptium.net)) and run this in a terminal:

```bash
keytool -genkeypair -keystore naizust.jks -storetype PKCS12 -alias naizust -keyalg RSA -keysize 4096 -validity 10000
```

It asks you to choose a password and then asks a few questions. You can answer those by pressing Enter and confirm at the end. Do not change the name `naizust` in the command.

Keep the file `naizust.jks` and the password in two different places, for example on a USB stick and in a password manager.

## 2. Give the key to the GitHub build (once)

Turn the file into text.

Mac or Linux:

```bash
base64 < naizust.jks > naizust.txt
```

Windows (PowerShell):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\naizust.jks")) | Set-Content naizust.txt
```

In the GitHub repository open **Settings → Secrets and variables → Actions → New repository secret** and create two secrets:

| Name | Value |
|---|---|
| `NAIZUST_KEYSTORE_BASE64` | the whole content of `naizust.txt` |
| `NAIZUST_KEYSTORE_PASSWORD` | the key password |

Then delete `naizust.txt`.

## 3. Build and install

1. On GitHub: **Actions → Android → Run workflow**, then choose the branch. The button appears once the workflow file is on the default branch.
2. When the build finishes, open it and download `naizust-apk` at the bottom of the page. The archive contains `app-release.apk`.
3. Open the file on the phone and allow installing from this source.

Install a new version over the old one without deleting it: poems and progress are kept.

## Check on the phone

- In airplane mode: find a poem, add it, write it from memory.
- The keyboard does not suggest words while you write from memory.
- Build again and install over the old version: poems and progress are still there.

## Before publishing on Google Play

- Check the list of authors in `tools/library/authors.txt`: dates of death, posthumously published texts, the rules of the countries where the app will be available. Remove doubtful authors and rebuild the library.
- Upload this same key to Play App Signing instead of creating a new one. Otherwise the store version will not install over the existing one.
- Google Play accepts AAB, not APK: you will need the `:app:bundleRelease` command.
- Prepare a privacy policy and a store description.
- Check Google's current closed testing requirements for new accounts.
