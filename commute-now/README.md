# Commute Now

An Android app that answers one question the instant you open it: **train or bike?**

One screen, no navigation. Real-time transit departures for your stops, filtered by whether you
can actually walk there in time, plus bike availability where you are and open docks where you're
going.

> **Status: scaffold.** The app builds and runs on fake data. The two network sources are stubbed
> behind interfaces. Read [DESIGN.md](DESIGN.md) first — it's the part meant for review.

## Requirements

- Android Studio (a version that ships AGP 9.3 support)
- JDK 17
- An Android device or emulator on API 26+

Versions are pinned in [`gradle/libs.versions.toml`](gradle/libs.versions.toml): AGP 9.3.1,
Gradle 9.5, Kotlin 2.4.10, Compose BOM 2026.08.00, `compileSdk` 37.

## Build and run

```bash
git clone <this-repo>
cd commute-now
./gradlew :app:installDebug
```

It runs on `FakeSources` out of the box — no API key needed to see the UI.

## Wiring up real data

1. Get a free 511 API key: <https://511.org/open-data/token>
2. `cp local.properties.example local.properties` and put the key in `FIVE_ELEVEN_API_KEY`
   (`local.properties` is git-ignored; see DESIGN.md §9 for what that does and doesn't protect).
3. Find your stop codes: `GET https://api.511.org/transit/stops?api_key=<key>&operator_id=SF`
4. Find your bike share system's GBFS URL in
   [MobilityData's catalog](https://github.com/MobilityData/gbfs/blob/master/systems.csv).
5. Fill in `CommuteSettings.PLACEHOLDER`, implement `FiveElevenTransitSource.departures` and
   `GbfsBikeShareSource.station`, then flip `ServiceLocator.USE_FAKE_SOURCES` to `false`.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

Covers the catchability arithmetic and the repository's degradation behaviour — that one failing
source doesn't take down the other, and that sections are emitted as they land.

## Layout

```
app/src/main/java/com/theogordon/commutenow/
├── MainActivity.kt              one activity, one screen
├── data/
│   ├── CommuteRepository.kt     concurrent fetch, per-section state, timeouts
│   ├── FakeSources.kt           plausible-but-awkward data for previews and dev
│   ├── model/                   Departure, BikeStation, SectionState, CommuteBoard
│   ├── transit/                 TransitSource + the 511 implementation
│   ├── bikeshare/               BikeShareSource + the GBFS implementation
│   └── settings/                what your commute actually is
├── di/ServiceLocator.kt         the whole object graph, by hand
└── ui/                          view model, screen, theme
```

## Where this lives

This project currently sits in a subdirectory of `theo-gordon.github.io` because the GitHub App
running the session couldn't create a new repository (`403 Resource not accessible by
integration`). It's self-contained and has no ties to the site around it. To give it its own
repo:

```bash
# from the root of theo-gordon.github.io, after creating an empty repo on GitHub
git subtree split --prefix=commute-now -b commute-now-only
git push git@github.com:theo-gordon/commute-now.git commute-now-only:main
```

That preserves the commit history for this directory. A plain `cp -r` and fresh `git init` works
too if the history doesn't matter.
