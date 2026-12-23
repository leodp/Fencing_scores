# Fencing Scores — Development Guide

This guide describes how the app is organized from a programming perspective: structures, data sets, algorithms, filters, file formats, persistence, and platform dependencies. Use it for maintenance, extensions, and partial or complete rewrites.

It describes the code as of development version 2.32 (`versionCode 22`). For user-facing behavior, see [README.md](README.md); for release history, see [CHANGELOG.md](CHANGELOG.md).

---

## 1. Technology and Build

| Item | Value |
|---|---|
| Platform | Android app, single module `:app` |
| Language | Java 21 |
| Build | Gradle 9.2.1 wrapper, Android Gradle Plugin 9.0.1 |
| SDK | `compileSdk 34`, `minSdk 30`, `targetSdk 34` |
| Package / applicationId | `com.fencing.scores` (debug: `com.fencing.scores.debug`) |
| Version source | `versionName` / `versionCode` in [app/build.gradle](app/build.gradle) |
| UI toolkit | AndroidX AppCompat, Material, ViewPager2, Fragments, LiveData/ViewModel; views are built **programmatically** (layouts are mostly empty containers) |
| External libraries | `com.google.zxing:core` (QR encode/decode), `com.journeyapps:zxing-android-embedded` (camera scanner) |
| Orientation | Forced landscape, forced light mode, no action bar |
| Permissions | `CAMERA` only (QR scanning); files use the Storage Access Framework |

Common commands (from the repository root):

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/Fence-debug.apk
./gradlew assembleRelease        # signed only if all FENCING_RELEASE_* env vars are set
./gradlew testDebugUnitTest      # JVM unit tests in app/src/test
./gradlew lint
```

Release signing reads `FENCING_RELEASE_STORE_FILE`, `FENCING_RELEASE_STORE_PASSWORD`, `FENCING_RELEASE_KEY_ALIAS`, and `FENCING_RELEASE_KEY_PASSWORD`; setting only some of them fails the build. Release builds use R8 full mode with aggressive options in [app/proguard-rules.pro](app/proguard-rules.pro).

---

## 2. Repository Layout

```
app/src/main/
  AndroidManifest.xml
  java/com/fencing/scores/
    MainActivity.java          Host activity, page navigation, crash flag, round recovery
    ScoresViewModel.java       Shared state for Rounds pages and Final rankings
    ui/
      MainPagerAdapter.java    Page list: Rounds1..N, Merged, KO, Final
      RoundFragment.java       Pool matrix (one instance per round)
      MergedFragment.java      Combined ranking table
      MergedImport.java        Pure-Java parser for Merged/Bouts CSV and QR payloads
      KOFragment.java          All KO modes, trees, propagation, rankings, KO I/O
      MixedKODraw.java         Pure-Java seeding for Mix-Rounds brackets
      KoViewport.java          ScrollView that arbitrates KO panning vs page swipes
      QrCaption.java           Draws the vertical caption + timestamp beside QR images
      FinalFragment.java       Final ranking display and CSV export
  assets/
    help.txt                   Text of the Rounds Help dialog
    BoutOrder.txt              Suggested bout orders for pools of 4..12+
    KO/ko_8..ko_128.json       Main-bracket definitions
  res/                         Icons, colors, themes, near-empty layouts
app/src/debug/                 Debug icon/resources (red background)
app/src/test/                  Unit tests (MergedImportTest, MixedKODrawTest)
fastlane/metadata/android/     F-Droid/Play store texts, changelogs, screenshots
metadata/com.fencing.scores.yml  F-Droid build recipe copy
screenshots/                   README screenshots
```

> The build only packages `app/src/main/assets`. Edit Help, bout-order, and bracket definitions there.

---

## 3. Architecture

### 3.1 Single activity, dynamic pages

[MainActivity.java](app/src/main/java/com/fencing/scores/MainActivity.java) hosts one `ViewPager2`. [MainPagerAdapter.java](app/src/main/java/com/fencing/scores/ui/MainPagerAdapter.java) builds:

| Index | Page | Fragment |
|---|---|---|
| `0 .. N-1` | Rounds1..RoundsN (`N = nrRounds`, 1..5) | `RoundFragment.newInstance(roundCode)` |
| `N` | Merged | `MergedFragment` |
| `N+1` | KO | `KOFragment` |
| `N+2` | Final | `FinalFragment` |

- Stable item IDs: rounds `1000 + index`, Merged `2000`, KO `2001`, Final `2002`.
- When `nrRounds` changes, `MainActivity` replaces the adapter and keeps the user on the logically equivalent page.
- Linear adjacent-page navigation: swipe through Round, Merged, KO, and Final one page at a time. Final and Round are not adjacent and have no direct one-step jump.
- Navigation helpers: `navigateToRoundPage`, `navigateToMergedPage`, `navigateToKOPage`, `navigateToFinalPage`.

### 3.2 State ownership

| State | Owner | Notes |
|---|---|---|
| Participant count, round count, names and matrices for every round, color theme | `ScoresViewModel` | Active round is mirrored into LiveData; other rounds live in maps |
| Merged rows | `MergedFragment.rows` | Also saved in `onSaveInstanceState` and `Merged_backup.csv` |
| KO trees, groups, mode, KO roster and renames | `KOFragment` fields | Persisted only through `KO_backup.csv` |
| Final ranking list | `ScoresViewModel.finalKORankings` | Calculated by `KOFragment` on request |

### 3.3 Data flow between pages

```
Rounds1..N ──(in-memory ViewModel snapshots)──► Merged  ── RELOAD Rounds
Merged ──(file: filesDir/Merged_backup.csv)──► KO        ── RELOAD, mode change, Mix availability, FinalPos tiebreaks
KO ──(ViewModel: requestKORankings → finalKORankings)──► Final
```

Important contracts:

1. **Merged → KO is file based.** `KOFragment` never reads `MergedFragment` memory; it parses `Merged_backup.csv` (columns found by header name: `Name` at index 1, `P`, `Grp`, `FinalPos`). Any change to the Merged backup format must keep KO parsing compatible.
2. **Final pulls from KO.** `FinalFragment.onResume()` sets `requestKORankings = true`; `KOFragment` observes it, calls `updateFinalRankingsFromCurrentKOState()`, and publishes the list. KO also republishes after renames.
3. **KO keeps its own roster.** `koParticipantNames` is a local copy so KO renames never modify the Rounds pages.

---

## 4. Core Data Structures

### 4.1 Rounds (`ScoresViewModel`)

| Constant | Value |
|---|---|
| `MIN_PARTICIPANTS` / `DEFAULT_PARTICIPANTS` / `MAX_PARTICIPANTS` | 5 / 10 / 128 |
| `MIN_ROUNDS` / `MAX_ROUNDS` | 1 / 5 |
| `MAX_SCORE` | 16 (score dialogs offer 0..15) |

Per round (`roundCode` 1..N):

- `String[] names` of length `nrPart`; `""` is an empty slot.
- `int[nrPart][nrPart] matrix`, where `matrix[i][j]` is **the touches scored by i against j**; `-1` means not fought. The diagonal is unused.
- `colorCycleIndex` for the round.

Rules and behaviors:

- `nrPart` is shared by all rounds; `setNrPart` resizes every round's arrays.
- A bout is stored only with two different scores. Equal scores or RESET store `-1` on both sides, so draws do not exist.
- Clearing a name clears that participant's row and column in the **active** round.
- `switchToRound(code)` persists the active round into the maps, then loads `code` into LiveData. `RoundFragment.onResume()` calls it, so the visible page is always the active round.
- Names are independent per round. Sorting (`setParticipantNamesDirect`) affects only the active round. `reorderAllRounds` exists but is not used by current sorting flows.
- Within the code, **a participant's identity is the name** (trimmed; Merged also lowercases). Users must give different participants different names.

### 4.2 Round statistics and ranking

Computed only for named participants against named opponents with both scores present:

| Column | Formula |
|---|---|
| `V` | bouts won |
| `→` | touches given |
| `←` | touches received |
| `I` | `→ − ←` |
| `%` | `round(100 × won / (won + lost))` |
| `P` | competition rank by `%` desc, `I` desc, `→` desc; equal triples share a rank (1, 2, 2, 4) |

Participants without any completed bout have no `P`. The same comparator is used for the on-screen matrix, CSV/QR export (`calculateRoundPositions`), and P sorting.

### 4.3 Merged rows (`MergedFragment.Row`)

| Field | Column | Meaning |
|---|---|---|
| `nr` | `Nr` | Display order, renumbered after merges |
| `name` | `Name` | Identity (case-insensitive in Merged) |
| `matches` | `#` | Bouts counted |
| `victories`, `given`, `received`, `index`, `percent` | `V`, `→`, `←`, `I`, `%` | Aggregated stats; in Merged, `% = round(100 × V / #)` |
| `p` | `P` | Rank **inside its group**; `0` means not usable for Mix-Rounds |
| `grp` | `Grp` | Group label `A`, `B`, … (disjoint participant sets) |
| `finalPos` | `FinalPos` | Unique overall seeding position used by KO |

### 4.4 KO structures (`KOFragment`)

```
Match            roundIdx, matchIdx, p1, p2, winner, score1, score2 (-1 = unset),
                 isLosers, treeId, displayColumn
RepechageTree    treeId, parentTreeId, parentRound, startColumn,
                 positionStart..positionEnd, rounds, subTrees
KOGroup          groupId (G1..), title, positionStart..positionEnd,
                 participants[] (padded with "Empty"), koSize, rounds
StoredMatchResult  used to carry repechage results across tree rebuilds
```

KO modes (`koModus`, saved in files):

| # | Label | Structure |
|---|---|---|
| 0 | KO | `koRounds` from `ko_<size>.json` |
| 1 | KO with Repechage | `koRounds` (without Third Place) + generated `RepechageTree`s |
| 2 | Quick KO 1:2 3:4 5:6... | `KOGroup`s of 2 by FinalPos |
| 3 | Quick KO 1-4 5-8 9-12... | `KOGroup`s of 4 by FinalPos |
| 4 | Quick KO 1-8 9-16 17-24... | `KOGroup`s of 8 by FinalPos |
| 5 | Mix-Rounds 1:1 2:2 3:3 | One `KOGroup` per P value |
| 6 | Mix-Rounds 1-2:1-2 3-4:3-4 | One `KOGroup` per pair of P values |
| 7 | Mix-Rounds 1-4:1-4 5-8:5-8 | One `KOGroup` per four P values |

Participant reference syntax inside matches:

| Token | Meaning |
|---|---|
| `1`, `2`, … | 1-based seed index in the KO roster (sorted by FinalPos) |
| `W<n>` | Winner of match `n` in the previous round of the same tree/group |
| `L<n>` | Loser of semifinal `n` (Third Place match) |
| `L_<tree>_R<r>_<m>` | Loser of match `m`, round `r`, in `<tree>` (repechage entry) |
| `W_<tree>_R<r>_<m>` | Winner inside a repechage tree |
| `Empty` | Bye / padding slot |
| any other text | Resolved participant name |

---

## 5. Page Logic

### 5.1 Rounds ([RoundFragment.java](app/src/main/java/com/fencing/scores/ui/RoundFragment.java))

The matrix fills 100% of the screen height: `cellHeight = screenHeight / (nrPart + 1)`.

| Element | Tap | Long-press |
|---|---|---|
| `Round Nr: N` header | Choose the number of rounds (1..5) | Same |
| Other headers except `P` | Show the Round QR | — |
| `V → ← I %` headers/cells | Cycle the color theme | — |
| `P` header | — | Toggle P sorting asc/desc |
| `Nr` cell | Show the next 6 suggested bouts (4..12 named participants, from `BoutOrder.txt`) | Rows `1..floor(N/2)`: remove the last participant; other rows: add one |
| Name cell | Edit the name (first letter capitalized) | Toggle A–Z / Z–A sorting |
| Bout cell (both names set) | Two score popups (A vs B, then B vs A), with Cancel/RESET | — |
| `P` cells | Open Help (Load/Save CSV, RESTORE crash, Load/Make QR, QUIT) | Toggle P sorting |

- Missing bouts are highlighted when the remaining named bouts are `> 0` and `<= 35%` of all named pairs.
- The last empty `P` cell displays `Help`.
- Sorting rearranges both names and matrix rows/columns; P sorting puts ranked rows first, then named unranked rows by name, then empty rows.
- Every bout/name/sort change writes the round backup.

**Import into a Round** (`applyImportedRoundData`):

- Restore (replace mode): use the loaded names/matrix as is.
- User CSV/QR import: keep the existing name order, append new names, and remap the imported matrix **by name**.
- Data whose header contains `FinalPos` is rejected as Merged data.

### 5.2 Merged ([MergedFragment.java](app/src/main/java/com/fencing/scores/ui/MergedFragment.java))

Toolbar: `RELOAD Rounds | Load CSV | Load QR | Add CSV | Add QR | Save CSV | Make QR | RESTORE`. The table is split into left/right halves. All cells except derived ones are editable; any edit recalculates `FinalPos`, writes the backup, and redraws. Clearing a name removes the row.

Sorting: long-press `Name`, `P`, or `FinalPos`; tap or long-press `Grp` (header or cells). Toggles are stable, so earlier sort keys remain as tie-breakers.

**RELOAD Rounds** (`loadRoundData` + `buildRoundGroups`):

1. Build each round's set of normalized names.
2. Identical sets → same group (stats summed). Disjoint sets → separate groups (`A`, `B`, …).
3. Any overlap between non-identical sets → **all rounds collapse into one group** and the toast `Same participant in distinct groups: MERGED` is shown.
4. Aggregate per name per group, then calculate `P` per group (`recalculatePByGroups`) and global `FinalPos`.

**Load (replace)**: rows are replaced as imported. Bouts data (Round CSV/QR) gets fresh `FinalPos`; Merged data keeps saved values.

**Add** (`applyImportedRows`) groups by **participant composition**, not by label:

- An imported group equal to an existing group → stats are summed into it.
- An imported group with no overlap → new group label.
- An imported group overlapping one existing group with different members, or overlapping several groups → collapse: merge by name, set every `P = 0`, `Grp = A`, and show the MERGED toast. (Mix-Rounds then becomes unavailable.)

**P vs FinalPos**:

- `P` (per group): sort by `%`, `I`, `→` desc, then `←` asc; complete ties are **shuffled randomly**, then P is assigned sequentially.
- `FinalPos` (global, `calculateFinalPositions`): same keys over all named rows, random tie shuffle, unique `1..n`. It also removes extra empty rows, keeping one.

> Random tie-breaking makes `P`/`FinalPos` non-deterministic for complete ties. Tests and rewrites should treat tied order as unspecified or inject the random source.

### 5.3 KO ([KOFragment.java](app/src/main/java/com/fencing/scores/ui/KOFragment.java))

Toolbar: mode spinner, `RELOAD`, `Load CSV`, `Load QR`, `Save CSV`, `Make QR`, `RESTORE`.

**Mode change / RELOAD** (`reloadFromMergedWithModus`):

- Reads `Merged_backup.csv`, keeps rows with names, and sorts by `FinalPos` (missing = 999).
- Modes 0–1: roster = sorted names; bracket size = next power of two; empty slots become `Empty`.
- Modes 2–4: consecutive chunks of 2/4/8 in FinalPos order, each padded to a power of two.
- Modes 5–7: rows with `P > 0` are grouped by P value(s); each group is seeded by `MixedKODraw.seed`.
- Mix-Rounds is enabled only when the Merged backup contains **more than one row with `P = 1`**.

**Standard bracket**: `loadKOTree` reads `assets/KO/ko_<size>.json` (sizes 8..128; fewer than 5 participants is unsupported). In repechage mode, the JSON's last round (Third Place) is dropped and repechage trees are generated instead.

**Repechage trees** (`buildRepechageSubTreesNew`): losers of each non-final round of a tree form a sub-tree, recursively.

- IDs from the main tree: round 1 losers `R1L`, round 2 losers `R1W2L`, round 3 losers `R1W2W3L`; from a sub-tree, `parentHistory + column + "L"` (for example `R1L2L`).
- Position ranges: each round's losers get the lower half of the parent's remaining range.
- `rebuildRepechageTreesFromCurrentState` regenerates trees after each result and reapplies stored results whose participants still match.

**Score entry**: two popups (0..15, Cancel, RESET, editable names). Higher score wins. After any change, `refreshKOStateAfterMatchUpdate` propagates winners (and losers into repechage), clears dependent later results when a winner changes, writes the backup, and redraws.

**Empty handling**: a real participant against `Empty` auto-wins 15:0. `Empty` never appears in Final.

**Renaming** (`editKOName` / `renameKO`): rejects empty names, commas, `Empty`, pure numbers, `W<n>`/`L<n>`, and names already used in KO. The rename is applied to the KO roster, all trees, groups and winners; the original name is kept in `originalNames` and saved as `#ALIAS`.

**Layout**: single-tree modes render columns with horizontal overlap when boxes would not collide; group modes render a wrapped grid of mini-brackets. `KoViewport` lets drags pan the bracket and hands off to page swipes at the content edge.

### 5.4 KO → Final ranking rules

All rules end with Merged `FinalPos` ascending as the last tie-breaker (missing = 999). Only decided results count; unplayed matches are neutral.

| Mode | Sort keys (best first) |
|---|---|
| KO | highest main round won ↓; not eliminated before eliminated; Third Place result; FinalPos |
| KO with Repechage | main round won ↓; not eliminated first; repechage rounds won ↓; shallowest winning tree (count of `L` in tree ID) ↑; not eliminated in repechage first; FinalPos |
| Quick / Mix | groups in order, never mixed; inside each group, progress score ↓ (`active at round r = 2r+1`, `eliminated at round r = 2r`, final winner/loser = `2R+1` / `2R`); FinalPos |

[FinalFragment.java](app/src/main/java/com/fencing/scores/ui/FinalFragment.java) shows 3 columns (gold/silver/bronze backgrounds for 1–3) and filters out empty names, `Empty`, `-`, and unresolved references (`W_`, `L_`, `MW`, `LW`, `ML`, `GFL`, `LBW`). Save writes `Rank,Name`.

---

## 6. Algorithms Worth Isolating

### 6.1 Bracket seeding (`MixedKODraw.bracketSeeding`)

Standard recursive seeding: `[0,1]` → for each doubling, slot `s` becomes `s, 2k-1-s`. Used for groups and Mix draws.

### 6.2 Mix-Rounds draw (`MixedKODraw.seed`)

1. Byes (`bracketSize − participants`) go to the best participants by `(P, FinalPos)`.
2. Remaining participants are ordered by `(P, group, FinalPos)`.
3. Special case: 16 participants = 4 groups × ranks 1–4 with no byes → fixed symmetric pairing table.
4. Otherwise, greedy swaps between participants of the **same P** minimize, in order: same-group overlap per bracket round (earliest round first), repeated group-pair counts in round 1 (sum of squares), and displacement from the original order.

Tests in [MixedKODrawTest.java](app/src/test/java/com/fencing/scores/ui/MixedKODrawTest.java) document expected pairings; supported limits are 8 groups and 32 participants per bracket.

### 6.3 Merged import parser (`MergedImport`)

Pure Java; it accepts Merged CSV/QR and Bouts (Round) CSV/QR, validates strictly, and returns detached rows plus a `bouts` flag. All invalid input throws `IllegalArgumentException("Invalid Merged or Bouts export.")`. Bouts data is converted into rows from the matrix; old Round QR data without a `P` trailer gets P computed with shared ties.

---

## 7. Filters and Validation Summary

| Where | Rule |
|---|---|
| All stats | Empty names are ignored; a bout counts only when both scores are `>= 0` |
| Round bout entry | Both names must be set; equal scores mean "not fought" |
| Round import | Merged headers (`FinalPos`) are rejected; participant count must be 5..128 |
| Merged import | Strict header validation; non-negative integers; P `<= n` for Bouts |
| Merged grouping | Name comparison is trimmed + lowercase |
| Mix-Rounds | Needs more than one `P = 1`; rows with `P = 0` are excluded |
| Upcoming bouts | 4..12 named participants and a matching `pool of N` entry |
| KO standard size | 5..128 participants |
| KO rename | No commas, no `Empty`, no numeric or `W/L<n>` tokens, unique |
| Final display | Placeholder and reference names are hidden |

---

## 8. File and QR Formats

All CSV files are comma separated **without quoting or escaping**. A comma inside a name corrupts the row (Merged QR replaces `,` by `;` in names; KO renaming forbids commas; Round names are not validated).

### 8.1 Round CSV (`BoutRounds_<N>R_YYYYMMDD_hh.mm.ss.csv`, round backups)

```
Nr,Name,1,2,...,n,V,→,←,I,%,P
1,Anna,,5,3,...,2,13,9,4,67,1
```

- Bout cells: score or empty (diagonal empty; legacy `X` accepted by the Merged parser).
- `V..%` are blank for empty names; `P` is exported for documentation and **recalculated on import**.

### 8.2 Round QR payload

`Base64(GZIP(UTF-8 text))` with no line wrapping. The text is:

```
ROUND_DATA
<n>
name1,name2,...,namen
s11,s12,...,s1n        (n matrix rows, -1 = not fought)
...
P,p1,p2,...,pn         (optional; empty = unranked)
```

### 8.3 Merged CSV / QR (`MergedRanking_YYYYMMDD_hh.mm.ss.csv`, `Merged_backup.csv`)

```
Nr,Name,#,V,→,←,I,%,P,Grp,FinalPos
```

The parser also accepts `Matches` for `#`, a missing `#` column (then `#` is derived from V and %), `->`/`<-`, and `Pos` for `FinalPos`. The QR payload is the same text, GZIP + Base64.

### 8.4 KO CSV / QR (`KO_results_YYYYMMDD_hh.mm.ss.csv`, `KO_backup.csv`)

```
#META,<koSize>,<repechage true|false>,<koModus 0..7>
Tree,Round,Match,Participant1,Score1,Participant2,Score2,Winner
#ROSTER,<Base64(JSON array of roster names)>
#ALIAS,<Base64(JSON ["currentName","originalName"])>        (0..n lines)
#GROUP,<G#>,<posStart>,<posEnd>,<title>,<Base64(JSON participants)>  (modes 2..7)
<tree>,<round 1-based>,<match 1-based>,<p1>,<s1>,<p2>,<s2>,<winner>
```

- `<tree>` is `R1`, a repechage ID (`R1L`, `R1W2L`, …), or a group ID (`G1`, …).
- **User CSV export** writes main-bracket participants as `"<seed> <name>"`; the **backup/QR** writes raw tokens (`1`, `W2`, names).
- Import (`processRestoredMatches`) handles: missing `#META` (mode inferred from tree IDs and group sizes), missing `Tree` column (older backups, assumed `R1`), missing `#ROSTER` (roster rebuilt from seed-prefixed tokens), and missing `#GROUP` (groups rebuilt from round-1 rows).

### 8.5 Final CSV (`Final_Rankings.csv`)

```
Rank,Name
```

### 8.6 QR images

QR codes are generated with ZXing, shown fullscreen (tap to close), and drawn next to a vertical `QrCaption` (`Pool Results`, `MergedRanking`, or the KO mode name) plus the local timestamp `YYYY.MM.DD HH:mm:ss`. The Rounds QR is overlaid on a faded screenshot of the matrix between the Name and `%` columns. Captions are outside the code and never part of the payload. QR input supports camera scanning or decoding a gallery image.

---

## 9. Persistence and Recovery

All internal files are in `Context.getFilesDir()` unless noted.

| File | Writer | Reader | Content |
|---|---|---|---|
| `Fencing_backup.csv` | Round 1 | Round 1 restore, Merged fallback, round-count recovery | Round CSV (legacy name for round 1) |
| `Fencing_backup_R<k>.csv` | Round k (k = 1..5) | Round restore, `detectRoundCountFromBackups` | Round CSV |
| `Merged_backup.csv` (+`.tmp`) | Merged, atomic replace | Merged restore, **KO** | Merged CSV |
| `KO_backup.csv` (+`.tmp`) | KO, atomic replace | KO restore at startup or RESTORE | KO CSV |
| `Documents/CRASH.txt` (external app files) | `MainActivity.onStart` | `MainActivity.onCreate` | Marker of an unclean exit |

Lifecycle:

1. `onStart` creates `CRASH.txt`; `onStop`/`onDestroy` delete it. If it exists at `onCreate`, `crashDetected = true` and a toast is shown.
2. At startup, `nrRounds` is recovered from contiguous valid `Fencing_backup_R1..Rn.csv` files.
3. Each Round restores its backup when crashed, or when the ViewModel has no data for that round and a backup exists.
4. Merged restores `Merged_backup.csv` when its rows are empty; after a crash, it falls back to RELOAD from Rounds.
5. KO restores `KO_backup.csv` when it has no trees, including mode, roster, aliases, and groups.
6. **QUIT** (Rounds Help) sets `cleanExitInProgress`, deletes `CRASH.txt` and all backups, and finishes the app; writers check this flag so no backup is recreated during shutdown.
7. Changing the number of rounds deletes backups of rounds that are removed or newly created, so stale data never appears in new pages.

---

## 10. Android Dependencies (Rewrite Map)

| Concern | Android implementation | Portable replacement idea |
|---|---|---|
| Page navigation | `ViewPager2` + `FragmentStateAdapter`, adjacent swipes | Tabs/stack with the same page order |
| Shared state | `ViewModel` + `LiveData` | Observable model / store |
| Tables and brackets | Programmatic `TableLayout`, `TextView`, `EditText`, custom drawing | Grid/canvas widgets |
| Dialogs and toasts | `AlertDialog`, `Toast` | Modal dialogs, notifications |
| File open/save | SAF `ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT` | Native file chooser |
| Internal storage | `getFilesDir()`, `getExternalFilesDir(DOCUMENTS)` | App data directory |
| QR generation | ZXing `MultiFormatWriter` → `Bitmap` | ZXing core works on any JVM |
| QR scanning | `zxing-android-embedded` camera activity, gallery `MediaStore` decode | Image-file decode with ZXing core; camera optional |
| Base64 | `android.util.Base64` (NO_WRAP) and `java.util.Base64` | `java.util.Base64` (formats are compatible) |
| JSON | `org.json` (bundled with Android) | Any JSON library |
| Version in Help | `PackageManager` `versionName` | Build-time constant |

Already platform-independent: `MixedKODraw` and most of `MergedImport` (it depends only on `MergedFragment.Row` and `ScoresViewModel.MAX_PARTICIPANTS`).

---

## 11. Known Technical Debt and Pitfalls

- **Large classes**: `KOFragment` (~5.7k lines), `RoundFragment` (~2.4k), `MergedFragment` (~2k) mix UI, domain logic, persistence, and I/O.
- **Removed dead code (2.28)**: the original single-page matrix implementation and color-config file in `MainActivity`, the unused `MergedActivity` and its layout, the unused `fragment_round.xml` layout, the orphaned `crash_detected.flag` cleanup in `MergedFragment`, the never-instantiated KO Grand Final / third-place fields, and the unused `ko_h*.json` assets. `losersRounds` in KO is **not** dead: it is a per-column view of all repechage trees used by propagation and rendering.
- **Duplicated logic**: ranking comparators, CSV writers, QR compression, color palettes, and rounded-button helpers are repeated per fragment. The fragments share the palette order `gold/coral, light blue/violet, light yellow/khaki, pale green/yellow-green, gray, cyan/green`.
- **CSV robustness**: no quoting; parsing uses `split(",")`; some writers use the platform default charset (UTF-8 on Android).
- **Randomness**: complete ties in Merged P and FinalPos are shuffled.
- **Implicit contracts**: KO depends on the Merged backup file and column names; Final depends on the KO request flag.
- **Unused root asset copies removed**: `KO/` and `txt/` duplicate copies are not part of the build; runtime assets are maintained only under `app/src/main/assets`.

---

## 12. Testing

Existing JVM tests in `app/src/test/java/com/fencing/scores/ui`:

- `MergedImportTest` — format acceptance, rejection, and Bouts conversion.
- `MixedKODrawTest` — seeding and cross-pool separation.

Run them with `./gradlew testDebugUnitTest`.

Recommended regression assets when changing behavior:

- Round CSVs with ties, empty names, and partial results.
- Merged CSVs covering identical, disjoint, and overlapping groups (RELOAD and Add).
- KO CSVs for each mode with partial results, Empty byes, renames, and older formats without `#META`, `Tree`, `#ROSTER`, or `#GROUP`.
- Expected Final rankings for each KO file.

---

## 13. Partial and Total Rewrite Architecture

The Android-independent rewrite foundations are implemented under
`app/src/main/java/com/fencing/scores/core`. The package boundaries below describe the current
architecture, not planned work.

### 13.1 Implemented layering

```
core (pure Java, no Android)
  model
    RoundMatrix and KoMode
  rounds
    RoundStats, shared P ranking keys and ordered round rankings
  merged
    MergedRow, MergedTable, P/Grp grouping, performance ranks, FinalPos
  ko
    MixedKODraw, KoReference, EmptyAutoAdvance, KoRanking
  io
    RoundCsvCodec, MergedCsvCodec, KoCsvCodec, QrPayloadCodec
  session
    KoBackupContract, SessionContract

platform (Android)
  pages and fragments, dialogs, file pickers, QR camera/rendering,
  Android storage, lifecycle cleanup, and UI rendering
```

### 13.2 Implemented core components

- `core.model.KoMode` preserves mode numbers 0..7 and identifies standard, repechage, Quick KO,
  and Mix-Rounds modes. It also provides the one-group fallback from Mix-Rounds to standard KO.
- `core.model.RoundMatrix` provides a defensive copy of bout-score matrices.
- `core.rounds.RoundRanking` and `RoundStats` implement Round bout statistics and shared P ranking
  behavior: percent, then index, then touches given.
- `core.merged.MergedTable` provides named-column lookup, distinct `Grp` counting, and P grouping.
- `core.merged.MergedRanking` implements Merged performance P positions and unique `FinalPos`
  ordering with tie blocks randomized consistently with the existing Android behavior.
- `core.ko.MixedKODraw` contains Mixed-KO bracket seeding and cross-group mixing.
- `core.ko.KoReference` resolves participant slots and winner/loser references.
- `core.ko.EmptyAutoAdvance` implements first-round Empty/bye advancement.
- `core.ko.KoRanking` implements progress-score ranking and FinalPos tie-breaking for KO modes.
- `core.io.RoundCsvCodec`, `MergedCsvCodec`, and `KoCsvCodec` preserve the Round, Merged, and KO
  CSV headers and match-row fields. `KoCsvCodec` is used when restoring group match results.
- `core.io.QrPayloadCodec` is the shared GZIP+Base64 implementation used by Round, Merged, and KO.
- `core.session.KoBackupContract` owns `#META`, `#ROSTER`, `#ALIAS`, `#GROUP`, `#POS`,
  Roster JSON/Base64 packing, and backup filenames.
- `core.session.SessionContract` owns CRASH.txt, Round/Merged/KO backup names, and clean-exit
  backup suppression policy.

### 13.3 Android integration status

The Android UI remains the platform presentation and storage layer:

- `RoundFragment` uses `QrPayloadCodec` and shared core ranking foundations.
- `MergedFragment` uses `QrPayloadCodec`, `MergedTable`, and `MergedRanking` for P/FinalPos work.
- `KOFragment` uses `KoMode`, `MixedKODraw`, `MergedTable`, `KoCsvCodec`,
  `QrPayloadCodec`, `KoBackupContract`, and KO ranking/position helpers.
- `MainActivity` uses `SessionContract` for the crash marker and clean-exit state.
- Bracket rendering, dialogs, file pickers, QR cameras, Android storage, ViewPager lifecycle,
  and UI observers remain intentionally platform-specific.

The large-fragment split is partial rather than complete: `KOFragment`, `MergedFragment`, and
`RoundFragment` still contain Android interaction and rendering code. Their pure logic has been
extracted and shared where it can preserve behavior without introducing Android dependencies.

### 13.4 Compatibility validation implemented

Unit tests cover:

- Defensive copying and `[i][j]` matrix semantics.
- Shared Rounds P ranking and complete-tie behavior.
- Merged performance P positions and unique tie-randomized FinalPos values.
- Distinct Merged group counting and P/Grp/FinalPos mapping.
- Mixed-KO seeding, winner/loser references, and Empty byes.
- KO backup metadata, Roster encoding, and KO match-row CSV fields.
- GZIP+Base64 QR payload round trips.
- Round, Merged, and KO CSV headers/fields and session backup filenames.

### 13.5 Future Linux and Windows desktop implementation

A desktop module is now scaffolded for Windows and Linux JavaFX builds. The application currently
provides a maximized usable-screen workspace, page navigation, and a reusable action catalog. A full
Linux or Windows Java desktop application is substantially easier to implement because
ranking, tournament grouping, KO seeding and propagation, CSV/QR codecs, and backup metadata
are available as Android-independent core packages.

- Use JavaFX or another desktop Java UI toolkit for the Windows/Linux presentation layer.
- Share `core` directly between Android and desktop builds instead of duplicating tournament rules.
- Add desktop implementations of file selection, storage paths, QR rendering/scanning, and session
  persistence behind platform interfaces.
- Keep Android storage names and backup formats compatible: `Fencing_backup.csv`,
  `Fencing_backup_R<N>.csv`, `Merged_backup.csv`, `KO_backup.csv`, and `CRASH.txt`.
- Keep QR payload compatibility as `Base64(GZIP(UTF-8 text))`; the rendered caption remains outside
  the payload.
- Add desktop-focused integration tests for file dialogs/storage, page navigation, and QR camera
  fallback behavior, while retaining the existing JVM core tests.
- Split `KOFragment`, `MergedFragment`, and `RoundFragment` into rendering, interaction, and core
  engine boundaries before adding another large front end.
- Prefer a shared desktop/Android application service layer rather than launching Android classes
  from a desktop process.

The desktop implementation should consume the existing core APIs first and only introduce
platform adapters for UI, filesystem, QR devices, and application lifecycle.

### 13.6 Compatibility invariants to preserve

- Matrix semantics: `[i][j]` = touches of i against j; `-1` = not fought; no draws.
- Ranking keys and tie rules for P (shared ranks in Rounds; unique ranks in Merged).
- Merged grouping and collapse rules, and `P = 0` meaning "Mix-Rounds unavailable".
- KO reference tokens, tree IDs, mode numbers 0..7, and `#META` / `#ROSTER` / `#ALIAS` / `#GROUP` lines.
- QR payload = `Base64(GZIP(UTF-8 text))`; the caption is outside the code.
- File names: `BoutRounds_<N>R_<timestamp>.csv`, `MergedRanking_<timestamp>.csv`, `KO_results_<timestamp>.csv`, `Final_Rankings.csv`.
- Backup filenames, the crash-marker lifecycle, and QUIT cleanup.

---

## 14. Release Checklist (Pointers)

1. Bump `versionCode` / `versionName` in [app/build.gradle](app/build.gradle).
2. Update [CHANGELOG.md](CHANGELOG.md) and add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
3. Update `assets/help.txt` if user-visible behavior changed.
4. Run unit tests and `lint`; build the release APK.
5. Tag the release on `main` (`vX.YY`); F-Droid builds from tags. See [Fdroid.md](Fdroid.md) for the full F-Droid procedure.
