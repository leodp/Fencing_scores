# Fencing Scores - Android App

A comprehensive Android application for managing fencing tournament scores, from pool rounds through knockout stages to final rankings. Built under the GNU General Public License V3.0.

## Installation

### F-Droid (Recommended)
[Download Fencing Scores from F-Droid](https://f-droid.org/packages/com.fencing.scores/).

### Current Release
Version 2.27 (`versionCode 17`) is the current official release on [`main`](https://github.com/leodp/Fencing_scores/tree/main). Tagged releases are available from GitHub Releases; F-Droid discovers tagged releases automatically from this repository.

### Development Version
Version 2.28 (`versionCode 18`) is under development on the `development/2.28` branch and is not an official release.

### GitHub Releases
Download the latest APK directly from [GitHub Releases](https://github.com/leodp/Fencing_scores/releases)

### Use guides
Find a pdf use guide in the GitHub project pages given above
For a video walk-through of the app watch https://youtu.be/ATKSMz1K58s

### Build from Source
See [Building the Project](#building-the-project) section below.

## Features

- **Dynamic Tournament Flow**: Rounds1..RoundsN (1..5) → Merged → KO → Final
- **Matrix-based pool scoring**: Track bout results between participants
- **Merged rankings**: Combine results from multiple pools
- **Knockout bracket**: Standard or repechage elimination brackets
- **Final rankings**: Consolidated tournament results
- **QR code data transfer**: Share data between devices. The image shows a vertical caption (`Pool Results`, `MergedRanking`, or the KO mode) followed by the local export time in `YYYY.MM.DD HH:mm:ss` format. The caption is outside the QR code and does not change the imported data.
- **Round documentation exports**: Export calculated P positions in CSV and QR data
- **Session persistence**: Rounds, Merged, and the selected KO mode/results resume on reopening; Help → QUIT starts clean
- **Touch-friendly interface**: Rounded buttons, easy score entry

## Pages Overview

### Round (Pool Phase)
- Matrix scoring grid for pool bouts
- Automatic calculation of V (victories), → (given), ← (received), I (index), % (win rate), P (position)
- Each Round page is independent and can use the same participants, different participants, or partial overlaps in different order
- Bout order suggestions
- Help dialog with Load CSV, Save CSV, RESTORE crash, Load QR, Make QR, and QUIT
- Color-coded result columns (cycling themes)
- Highlighting missing bouts when 25% or less results are missing

### Merged (Rankings Combination)
- Combine results from multiple pools
- Split table view (left/right rankings)
- Buttons: RELOAD Rounds, Load CSV, Load QR, Add CSV, Add QR, Save CSV, Make QR, RESTORE
- Editable fields with automatic re-ranking
- Grouping merge routine:
  - exact same participant sets are merged into one group
  - fully disjoint participant sets stay separated
  - if any participant overlaps between non-identical sets, all groups are merged together
- Import ADD with name-overlap handling:
  - Append results to already imported participants (merge by name)
  - Add as distinct mixed group (sets `P=0` to disable ambiguous KO-Mixed grouping)
- Includes `#` column (total matches) for robust aggregation across mixed participant overlaps

### KO (Knockout Phase)
- Visual bracket display with boxes for each match
- **8 KO modes** via pulldown menu:
  - **KO** — Standard single-elimination
  - **KO with Repechage** — Double elimination for losers
  - **Quick KO 1:2** — #1 vs #2, #3 vs #4, etc.
  - **Quick KO 1-4** — Groups of 4 by FinalPos ranking
  - **Quick KO 1-8** — Groups of 8 by FinalPos ranking
  - **Mix-Rounds 1:1 2:2** — Groups by P value (one P per group)
  - **Mix-Rounds 1-2:1-2** — Groups by paired P values
  - **Mix-Rounds 1-4:1-4** — Groups of 4 P values
- Mix-Rounds interleaves pools to reduce same-pool encounters across successive bracket rounds; mixed draws support up to 8 groups and 32 participants per bracket
- Automatic participant seeding from Merged rankings
- Compact bracket layout with horizontal overlap when possible
- Toolbar: KO mode, RELOAD, Load CSV, Load QR, Save CSV, Make QR, RESTORE
- Support for 8, 16, 32, 64 participant brackets (auto-padded with Empty)
- Color themes synced with Round page
- Repechage reference handling keeps winner/loser names aligned even when some matches are still unplayed (strict winner-ref matching, unresolved refs remain placeholders)

### Final (Results)
- 3-column final rankings display
- Filters empty/placeholder entries
- SAVE button for CSV export
- Long-press to return to Round page

## Screenshots — Development Version 2.28

These screenshots show the development build of version 2.28; they are not screenshots of the current official release.

1. [Round 1](screenshots/01_Round1.jpg)
2. [Rounds help](screenshots/02_RoundsHelp.jpg)
3. [Rounds QR output](screenshots/03_RoundsQRout.jpg)
4. [Bouts](screenshots/04_Bouts.jpg)
5. [Pool next](screenshots/05_PoolNext.jpg)
6. [Pools number](screenshots/06_PoolsNr.jpg)
7. [Merged](screenshots/07_Merged.jpg)
8. [KO menu](screenshots/08_KO_menu.jpg)
9. [KO](screenshots/09_KO.jpg)
10. [Repechage](screenshots/10_Repechage.jpg)
11. [Quick KO](screenshots/11_KOquick.jpg)
12. [Mixed KO](screenshots/12_KOmixed.png)
13. [Results](screenshots/13_Result.jpg)
14. [Load QR source](screenshots/15_LoadQRsource.png)
15. [CSV example](screenshots/16_CSVexample.png)

## Project Structure

```
Fencing_scores/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/fencing/scores/
│       │   ├── MainActivity.java
│       │   ├── ScoresViewModel.java
│       │   └── ui/
│       │       ├── RoundFragment.java
│       │       ├── MergedFragment.java
│       │       ├── KOFragment.java
│       │       └── FinalFragment.java
│       ├── res/
│       │   ├── drawable/
│       │   ├── layout/
│       │   ├── mipmap-*/
│       │   └── values/
│       └── assets/
│           ├── help.txt
│           ├── BoutOrder.txt
│           └── ko_*.json
├── KO/
│   └── ko_*.json, ko_h*.json
├── txt/
│   ├── help.txt
│   └── BoutOrder.txt
├── build.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle
```

## Requirements

- Android SDK (API 30+, target API 34)
- Java 21+
- Gradle 9.2+

## Building the Project

### Prerequisites

1. **Install Android Studio** or Android SDK
2. **Set SDK location** in `local.properties`:
   ```
   sdk.dir=C:\\path\\to\\your\\Android\\Sdk
   ```

### Build Commands

```bash
# Debug APK (for development)
./gradlew assembleDebug

# Release APK (for distribution)
./gradlew assembleRelease
```

The generated APKs will be located at:
- Debug: `app/build/outputs/apk/debug/Fence-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

## Navigation

- **Swipe left/right**: Navigate between pages in order Round → Merged → KO → Final → Round
- **Long-press** on Final page: Jump directly to Round page

## Button Colors

- **Green (#388E3C)**: RELOAD buttons
- **Blue (#1565C0)**: Standard action buttons
- **Red (#D32F2F)**: SAVE and QUIT buttons

## Data Persistence

- **Auto-backup**: Each page saves to `*_backup.csv` after changes
- **Crash recovery**: RESTORE buttons load from backup files
- **Clean quit**: QUIT removes all backup files so next startup begins empty
- **CSV export**: SAVE buttons allow user-selected file location
- **QR transfer**: Data can be shared between devices via QR codes

## Multi-Round Header

- Round Name header now shows `Round Nr: X`
- Click and long-press both open the `Rounds Nr. in the pool` selector

## Merged Sorting

- Long-press `Name` cells toggles name order `A-Z` / `Z-A`
- Long-press `P` cells toggles P order increasing / decreasing
- Click or long-press `Grp` header toggles Grp order `A-Z` / `Z-A`
- Long-press `Grp` value cells toggles Grp order `A-Z` / `Z-A`
- Long-press `FinalPos` cells toggles FinalPos order increasing / decreasing

## Ranking System

Participants are ranked by:
1. **Win percentage** (descending)
2. **Index** (descending) - given minus received
3. **Given points** (descending)
4. **Equal position** - if all criteria tied

## Technical Details

- **KO Box Height**: 32dp per match box
- **Button Corners**: 8dp rounded corners
- **Full screen**: No action bar

## License

This project is licensed under the GNU General Public License V3.0.

## Icon

Release builds use the fencer-with-epee icon on a dark blue (#001582) background. Debug APKs use `fencer_DevRel.jpg` with a red (#C30000) background. Both support adaptive icons for round and shaped launchers.

## Version

Current release: **V2.27**; development version: **V2.28** on `development/2.28` — See [CHANGELOG.md](CHANGELOG.md) for full history.

## Development

See [Fencing_scores.md](Fencing_scores.md) for the user guide (printable PDF: [Fencing_scores_User_Guide.pdf](Fencing_scores_User_Guide.pdf), rebuilt with `python tools/build_user_guide_pdf.py`).

See [DEVELOPMENT.md](DEVELOPMENT.md) for the software structure, data model, algorithms, file formats, and rewrite guidance.
