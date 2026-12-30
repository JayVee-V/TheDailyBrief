# NewPaper

**The newspaper, reinvented.**

NewPaper (formerly The Morning Brief / The Daily Brief) is a customizable Android newspaper with finite daily editions rather than a continuously refreshing feed. No account or hosted NewPaper backend is required.

## Download

Get the signed APK from [GitHub Releases](https://github.com/JayVee-V/TheDailyBrief/releases). NewPaper 0.9.0 Test 3 uses the same Android application ID and signing identity as Test 2.

## The daily paper

Only the active tab and the thin card outlines pick up the section color. Under Settings, tap a group to expand it.

- **Local** keeps weather, pollen and respiratory illness on separate optional cards. Tap the trends link for weekly flu, RSV and COVID-19 emergency visit data. Health service areas can include several counties. Statewide data is labeled separately. A dash indicates missing data.
- **National** and **World** use the same story layout as Local, including publisher timestamps when available. Save moves a story to Features.
- **Features** keeps saved articles and feature stories together. Use **Clear card** to remove one article and **Get new stories** when the shelf is empty. You can collect earlier from Settings.
- **Leisure** offers 32 games and puzzles, comic subscriptions, the Garfield Minus Garfield archive, The Far Side classics, memes, horoscopes by sign and daily Christian devotions. Choose each option separately. Use **Update Leisure** to check for later posts. Source diagnostics includes links to the publishers.

The app checks for a new edition each morning, scheduled for 4:45 a.m. subject to Android scheduling. Manual updates remain available in Settings.

## Privacy and sources

Location settings, reading history, saved articles, preferences and cached editions are stored on the device. NewPaper contacts discovery, weather and content providers directly. The illness card requests [CDC public data](https://data.cdc.gov/d/rdmq-nq56) by county and state. It sends no street address or GPS coordinates. The pollen link sends the saved ZIP to Pollen.com when opened.

Selected daily readings request Horoscope.com by sign or Bible Gateway for Morning and Evening. Cards link to the full reading even if no dated preview is available. New comics and collections depend on publishers’ feeds and page formats. Some sites may restrict access. Imgur defaults to creator links. Builds with a registered public Imgur client ID supplied as IMGUR_CLIENT_ID can request submissions. Never provide a client secret.

## Build

The current Android source is in `expanded/`. With Java 17, Gradle 8.9 and Android SDK 35:

```sh
gradle -p expanded :app:assembleDebug
```

The ordinary CI build produces an Actions artifact for development. Installable phone releases are separately built and signed with the persistent signing key and checked against the previous v0.9.0-test.2 release certificate before publication. Use those signed releases for in-place updates.

- minSdk 26 (Android 8)
- targetSdk / compileSdk 35
- Java 17
- No AndroidX/runtime third-party libraries

The existing package ID `org.morningbrief.app` and stored-data identifiers intentionally retain their historical names for upgrade compatibility.
