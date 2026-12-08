# Translating ZibZip

ZibZip stores its English UI text in [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml). Gradle builds the per-app language list automatically from your translation folder, so Android 13 and newer devices show added languages under **Settings > App language** as well as in system language settings.

## Add or update a language

1. Fork the repository and branch from `main`.
2. Copy translatable `<string>` and `<plurals>` entries from [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) into `app/src/main/res/values-<lang>/strings.xml` (for example `values-de/strings.xml` or `values-pt-rBR/strings.xml`).
3. Translate the text inside each `<string>` and `<plurals>` tag, skipping any entry marked `translatable="false"`.
4. Open a pull request against `main`, keeping one language per pull request when possible.

Every pull request against `main` runs `./gradlew assembleDebug testDebugUnitTest detekt lintDebug` in [the CI workflow](.github/workflows/ci.yml). Partial translations are allowed because missing strings fall back to English at runtime and `MissingTranslation` is treated as a warning in [the app build configuration](app/build.gradle.kts), while invalid XML, broken format placeholders, and missing plural quantities still fail lint (`abortOnError = true`).

## Translation rules

- Leave `translatable="false"` entries (brand names, social handles, `SHA-256`, `UTF-8`, and unit formats) out of your `values-<lang>/strings.xml` file.
- Keep format placeholders such as `%1$s`, `%2$d`, and `%d` intact; move them within a sentence to match your language's word order.
- Add all plural categories (`zero`, `one`, `two`, `few`, `many`, `other`) that your language uses for every `<plurals>` block you translate.
- Escape literal apostrophes as `\'` (or write typographic `\u2019`), escape ampersands as `&amp;`, and keep `\n` line breaks.
- Keep archive formats (`ZIP`, `7z`, `TAR`, `RAR`) and encryption labels (`AES-256`) unchanged.
- Do not add a manual `locales_config.xml` file or edit [`app/src/main/res/resources.properties`](app/src/main/res/resources.properties); Gradle reads `unqualifiedResLocale=en-US` and generates the locale config during the build.

Right-to-left (RTL) scripts are supported in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml), and file path fields already force left-to-right display in the UI. Write sentences naturally for RTL without inserting manual directional markers around `%1$s` path placeholders.

## Verify locally

If you have the Android SDK and NDK set up (see [build prerequisites](README.md#prerequisites)), run Android Lint before opening a pull request:

```bash
./gradlew lintDebug
```
