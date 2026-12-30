# Building TitanQuarry

Use **JDK 17** and run the commands from the repository root. The Gradle wrapper
downloads Gradle, Forge 47.4.32 for Minecraft 1.20.1 and any extra toolchains
on the first build. On Windows, replace `./gradlew` with `.\gradlew.bat`.

## Build the mod

```sh
./gradlew clean build
```

This runs the JUnit tests and remaps the mod for Forge. Install the following file
in the profile’s `mods` directory. Keep the `-unobfuscated.jar` for development.

```text
build/libs/TitanQuarry-1.20.1-0.16.0-beta.2.jar
```

On Windows, run `.\build-titan.ps1` in PowerShell if Java has trouble with
non-ASCII paths. It builds in a fresh temporary directory and copies only the
remapped JAR back to `build/libs`.

**Build releases without `-PgameTests`, `-Pbenchmark` or `-Ppreview`.**
These switches add test or recording code to the main source set.

## Run checks

| Command | What to check |
| --- | --- |
| `./gradlew test` | JUnit report in `build/reports/tests/test/index.html` |
| `./gradlew runGameTestServer -PgameTests` | Forge GameTests in a flat world under `build/titan-gametest` |
| `./gradlew clean runGameTestServer -Pbenchmark` | Storage and fleet timings under `Titan benchmark` and `Titan fleet` in the log. Use HotSpot JDK 17. |
| `./gradlew runClient` | Interactive development client with its own `run/` directory |

## Preview a scene

```sh
./gradlew runClient -Ppreview -Pdeploy
```

This opens a fresh test world, checks frame clearance and drilling, writes
`run/deploy-*.png` and exits. Replace `-Pdeploy` with `-Pslope` for uneven terrain,
`-Pflood` for drainage, `-Pintro` for onboarding or `-Plocales` for translations.

Use `-Pworkshop` instead of `-Pdeploy` to capture the 18 live recipe grids
from the in-game workshop as `run/workshop-*.png`.

For a 12-second deployment capture, append `-Precord`. Leave the window at
1280 × 720 and allow 2.5 GiB for the 720 raw frames in `run/titan-deploy.rgba`.

## Artwork and project links

Edit [the drill emblem](media/titan-logo.svg) and [the Mechanic banner](media/mechanic-banner.svg) directly in SVG. The site uses the vectors. Forge needs a square PNG, and the repository and link previews use a wide PNG.

With Python, Playwright and its Chromium browser installed, run `python tools/check_site.py` to verify the download URL, gallery links and interactive recipes against the mod. To refresh both artwork exports, run the following commands from the project root.

```sh
python tools/export_brand.py logo
python tools/export_brand.py banner --output docs/media/mechanic-banner.png
```

After publishing on Modrinth, set its HTTPS project URL in `platformUrls` in [site.js](site.js). Replace the matching pending label under the download links in the [README](../README.md) and the [Russian](ru.md), [Spanish](es.md) and [Armenian](hy.md) versions.
