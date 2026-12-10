# Fence! — Fencing Scores User Guide

<p class="cover-image"><img src="icon_img/fencer.jpg" alt="Fence! app icon" width="260"></p>

<p class="cover-subtitle">A step-by-step guide to running a fencing pool, its knockout, and the final results</p>

<p class="cover-version">Version 2.29 (development) — December 2026</p>

<!-- TOC -->
## Contents

1. [About Fence!](#1-about-fence)
2. [Key Ideas Before You Start](#2-key-ideas-before-you-start)
3. [Step by Step: A Standard Tournament](#3-step-by-step-a-standard-tournament)
4. [Other KO Formats](#4-other-ko-formats)
5. [Sharing and Archiving Results](#5-sharing-and-archiving-results)
6. [Correcting Mistakes](#6-correcting-mistakes)
7. [Reference](#7-reference)
8. [Troubleshooting and FAQ](#8-troubleshooting-and-faq)
9. [App Icons](#9-app-icons)
10. [License, Links, and Contact](#10-license-links-and-contact)
- [Appendix A: Several Pools, Rounds, and Devices](#appendix-a-several-pools-rounds-and-devices)
- [Appendix B: Mixed KO (Mix-Rounds)](#appendix-b-mixed-ko-mix-rounds)
<!-- /TOC -->

## 1. About Fence!

**Fence!** (Fencing Scores) is a free Android app for running a small fencing tournament without paper sheets or a computer. It takes you from the first pool bout to the final podium:

- record pool bouts and get victories, touches, indicator, percentage, and positions instantly;
- build the seeding for the knockout (KO) from the pool;
- run the KO as a classic table, with repechage, or as quick placement bouts;
- produce a complete final classification;
- save results as CSV files or share them as QR codes, without internet or accounts.

For larger events, the app can also combine several pools, repeated rounds, or pools fenced on different devices, and draw a KO that mixes the pools. These advanced uses are described in the appendices.

### 1.1 Devices and Installation

| Item | Requirement |
|---|---|
| Operating system | Android 11 or newer |
| Devices | Phones and tablets; the app always runs in landscape |
| Permissions | Camera only, to scan QR codes (optional) |
| Network | Not required |

Install the app from **F-Droid** (<https://f-droid.org/packages/com.fencing.scores/>) or download the APK from **GitHub Releases** (<https://github.com/leodp/Fencing_scores/releases>). The app is not available for iOS, Windows, or Linux.

A **video walk-through** of the app is available at <https://youtu.be/ATKSMz1K58s>.

## 2. Key Ideas Before You Start

**Pages.** The app is a row of pages that you move through by swiping: **Pool → Merged → KO → Final**. Swipe left for the next page and right for the previous one.

> **Navigation limit:** There is no direct one-step jump between Final and Round. From Final, swipe back through KO and Merged to reach Round. From Round, swipe forward through Merged and KO to reach Final.

- **Pool** (shown as `Round Nr: 1`): the pool sheet where you record the bouts.
- **Merged**: the ranking table that becomes the seeding for the KO.
- **KO**: the knockout table.
- **Final**: the final classification.

**Names identify fencers.** The app recognizes a fencer only by name. Two different people must never share a name: if two fencers are both called "Anna", write "Anna B." and "Anna K.".

**Two kinds of position.** `P` is a fencer's position in the pool. `FinalPos` (on the Merged page) is the seeding used to build the KO. With one pool, they are normally the same.

**Everything is saved automatically.** Every change is backed up immediately. If the app is closed or crashes, it resumes where you left off. Only **QUIT** deletes the backups (see [Step 9](#step-9-close-the-tournament)).

## 3. Step by Step: A Standard Tournament

This chapter follows a standard tournament: **one pool of 8 fencers**, followed by a **classic KO** and the final classification. The same steps apply to any pool size.

### Step 1: Enter the Fencers

When the app opens, you see the pool page (`Round Nr: 1`) with 10 empty rows.

1. Tap an empty name cell, type the name, and press **Done**. The first letter is capitalized automatically.
2. Repeat for every fencer. Leave unused rows empty; they are ignored.
3. Adjust the number of rows if you like:
    - long-press a number in the **`Nr` column, bottom half** of the table, to **add** a row;
    - long-press a number in the **`Nr` column, top half**, to **remove** the last row.

A pool holds 5 to 128 rows.

> **Tips**
>
> - The order of the names is free; it does not influence the ranking.
> - Long-press a name to sort the table A–Z (long-press again for Z–A). Results move with their fencers.
> - Clearing a name deletes that fencer's bouts. To fix a misspelled name, just overwrite it: the bouts are kept.

### Step 2: Record the Bouts

To record a bout, tap the cell where the two fencers meet (row of the first fencer, column of the second). Both names must be filled in.

![Score popup](screenshots/04_Bouts.jpg)
*Figure 1 — Recording Puma against Leo: first Puma's touches, then Leo's.*

1. The first popup shows `Puma Vs Leo`: tap **Puma's** touches (0–15).
2. A second popup appears with the names reversed: tap **Leo's** touches.
3. The result is written into both cells and the whole table is recalculated.

**CANCEL** closes the popup without changes; **RESET** deletes the bout. Two equal scores are treated as "not fenced" and the bout is cleared, because a pool bout always has a winner.

Here is a pool of 8 in progress:

![Pool table](screenshots/01_Round1.jpg)
*Figure 2 — A pool of 8, almost complete.*

| Column | Meaning |
|---|---|
| `Nr` | Row number |
| `Round Nr: 1` | Fencer names |
| `1 … n` | Touches scored by the row fencer against the column fencer |
| `V` | Victories |
| `->` / `<-` | Touches given / received |
| `I` | Indicator = given − received |
| `%` | Percentage of bouts won |
| `P` | Position in the pool |

How to read the colors:

- **Blue** score: the row fencer won the bout; **red**: they lost it.
- **Black**: the diagonal (a fencer cannot meet themselves).
- **Gray**: once only 35% or fewer of the bouts are left, the missing bouts turn gray, so you can see at a glance who still has to fence.
- Every fifth row and column is lightly tinted to help you follow long rows.
- Tap a `V`, `->`, `<-`, `I`, or `%` cell to change the **color theme**; the Merged and KO pages follow the same theme.

### Step 3: Follow the Pool's Progress

**What to fence next.** Tap any number in the `Nr` column to see up to six bouts that are still missing, in the standard pool order. The popup closes by itself after 5 seconds. This is available for pools of 4 to 12 fencers.

![Next bouts](screenshots/05_PoolNext.jpg)
*Figure 3 — The next bouts still to be fenced.*

**How the pool is ranked.** Every fencer with at least one completed bout gets a position `P`, calculated by:

1. win percentage `%` (higher is better);
2. indicator `I` (higher is better);
3. touches given `->` (higher is better).

Fencers equal on all three share the same position (for example 1, 2, 2, 4). Positions are updated after every bout.

> **Tip:** Long-press a `P` cell to sort the table by position (long-press again to reverse). This is handy for announcing the pool results.

### Step 4: Secure the Pool Results

The app saves every change automatically, but a copy outside the app protects you against a lost or broken phone.

Tap any **`P` cell** to open the **Help** popup:

![Help popup](screenshots/02_RoundsHelp.jpg)
*Figure 4 — The Help popup of the pool page.*

| Button | Use it to |
|---|---|
| **Save CSV** | Save the pool as a file |
| **Make QR** | Show the pool as a QR code (a screenshot of it is a quick record) |
| **Load CSV** / **Load QR** | Load a saved pool |
| **RESTORE crash** | Reload the pool from its automatic backup |
| **QUIT** | End the tournament and delete all backups (see Step 9) |

Below the buttons, Help shows the app version and a short guide. CSV files and QR codes are described in [chapter 5](#5-sharing-and-archiving-results).

### Step 5: Create the KO Seeding

Swipe left from the pool to the **Merged** page and press **RELOAD Rounds**, then confirm. The app copies the pool results into a ranking table:

| Column | Meaning |
|---|---|
| `Nr`, `Name` | Row number and fencer |
| `#` | Bouts fenced |
| `V`, `→`, `←`, `I`, `%` | The pool results |
| `P` | Position in the pool |
| `Grp` | Pool letter (always `A` with one pool) |
| `FinalPos` | Seeding for the KO |

`FinalPos` ranks the fencers by `%`, then `I`, then touches given, then fewest touches received. Unlike `P`, every fencer gets a different `FinalPos`: fencers with exactly the same results are put in random order.

**Check the table before going on.** You can tap a value to correct it (`Name`, `#`, `V`, `→`, `←`, `I`, `%`, `P`); `FinalPos` is recalculated automatically. Clearing a name removes that fencer, for example someone who withdrew before the KO. Long-press `Name`, `P`, or `FinalPos` to sort the table.

> **Tips**
>
> - If two fencers are tied and you prefer to decide their order yourself (for example by drawing lots), edit one of their values.
> - **RELOAD Rounds** rebuilds the table from the pool and overwrites manual corrections. Make your corrections after the last RELOAD.

### Step 6: Prepare the KO

Swipe to the **KO** page. The black button at the top left shows the KO format; the standard format is **KO**. Press **RELOAD** and confirm: the KO table is built from `FinalPos`.

![KO format menu](screenshots/08_KO_menu.jpg)
*Figure 5 — The KO format menu, open over a standard KO table.*

In the standard KO:

- seed 1 meets the last seed, seed 2 the second-to-last, and so on, so the best fencers can only meet in the last rounds;
- the table size is the next power of two (8, 16, 32, …); missing places are **byes** ("Empty"), and the fencer facing a bye goes through automatically 15:0;
- the two semifinal losers fence a **bronze match** for 3rd and 4th place.

The KO needs at least 5 fencers and supports up to 128. The other formats in the menu are described in [chapter 4](#4-other-ko-formats).

> **Important:** choosing another format, or pressing **RELOAD**, rebuilds the KO from the Merged page and **clears all KO results**. Choose the format before the first KO bout.

### Step 7: Run the KO

Each box is a bout: `seed NAME Vs seed NAME score`.

- The number before a name is the fencer's seed (`FinalPos`).
- **Blue** name: winner. **Red** name: loser. `x:x`: not fenced yet.
- `W1 Vs W2` means "winner of bout 1 against winner of bout 2" of the previous round; the names appear as soon as those bouts are recorded.

To record a result, tap the box and enter both fencers' touches, exactly as in the pool (two popups, **CANCEL**, **RESET**). Winners move forward automatically. If you change an earlier result, the later bouts that depended on it are cleared, because their fencers changed.

**Moving around.** Drag anywhere to scroll a large table. Keep dragging sideways at the edge of the table to change page.

**Renaming during the KO.** If a name is wrong, tap it at the top of the score popup and type the new name. It changes everywhere in the KO and on the Final page, but not on the pool page. Names must be unique, cannot contain commas, and cannot be just numbers.

### Step 8: Read the Final Ranking

Swipe to **Final**. The ranking is recalculated every time you open the page, even while the KO is still running:

![Final rankings](screenshots/13_Result.jpg)
*Figure 6 — A final classification, with gold, silver, and bronze.*

- Fencers who went further in the KO rank higher; the final and the bronze match decide places 1–4.
- Fencers eliminated in the same round are ordered by their `FinalPos` from the pool.

Press **SAVE** to store the ranking as `Final_Rankings.csv` (`Rank,Name`).

### Step 9: Close the Tournament

1. Save what you want to keep: the pool (Save CSV in Help), Merged (**Save CSV**), KO (**Save CSV**), and Final (**SAVE**).
2. Open Help on the pool page (tap a `P` cell) and press **QUIT**.

QUIT deletes all backups and closes the app; the next start is empty and ready for a new event. If you just close the app without QUIT, everything is still there next time.

## 4. Other KO Formats

Besides the standard **KO**, the format menu (Figure 5) offers formats that give fencers more bouts or that save time. Choose the format in Step 6, before the first KO bout.

| Format | Best for |
|---|---|
| **KO** | The classic direct-elimination table with a bronze match |
| **KO with Repechage** | Giving everyone more bouts: losers continue and fence for every place |
| **Quick KO 1:2 3:4 5:6…** | Very little time: one bout per pair of adjacent places |
| **Quick KO 1-4 5-8 9-12…** | Little time: mini-tables of 4 deciding each block of places |
| **Quick KO 1-8 9-16 17-24…** | Mini-tables of 8 deciding each block of places |
| **Mix-Rounds …** | Several separate pools only; see [Appendix B](#appendix-b-mixed-ko-mix-rounds) |

### 4.1 KO with Repechage

In a standard KO, half the fencers are out after their first bout. With repechage, **every fencer fences for an exact place**:

- the main table works as a standard KO and decides places 1–2;
- the losers of the first round fence a consolation table for the lower half of the places (in a table of 16: places 9–16);
- the losers of the second round fence for the next block (places 5–8), and so on;
- the consolation tables repeat the same idea for their own losers.

![KO with repechage](screenshots/09_KO.jpg)
*Figure 7 — The main table of a KO with repechage, partly fenced.*

The consolation tables appear below the main table; scroll down to see them:

![Repechage](screenshots/10_Repechage.jpg)
*Figure 8 — The consolation tables below the main table.*

Placeholders such as `L1.5` (loser of round 1, bout 5) or `W2.2` (winner of round 2, bout 2) are replaced by names as soon as those bouts are recorded. On the Final page, the consolation results decide the order among fencers eliminated in the same round of the main table.

### 4.2 Quick KO for Placement Bouts

Quick formats are useful when time is short. The ranking is cut into blocks, and each block fences a small independent table that only decides its own places:

- **1:2 3:4 5:6…** — seeds 1 and 2 fence once for 1st and 2nd place, seeds 3 and 4 for 3rd and 4th, …;
- **1-4 5-8…** — mini-tables of four (seed 1 against 4, 2 against 3, then the final);
- **1-8 9-16…** — mini-tables of eight.

![Quick KO](screenshots/11_KOquick.jpg)
*Figure 9 — Quick KO 1-4: four independent mini-tables.*

A fencer can never move out of their block: winning "Quick 5-8" gives 5th place.

## 5. Sharing and Archiving Results

### 5.1 QR Codes

**Make QR** shows the data as a full-screen QR code; tap it to close. A caption beside the code says what it contains (`Pool Results`, `MergedRanking`, or the KO format) and when it was created. On the pool page the code is drawn over a faded picture of the table, so a screenshot is also a readable record. You can also tap most pool column headers to show the QR code directly.

![QR code of a pool](screenshots/03_RoundsQRout.jpg)
*Figure 10 — A pool QR code with caption and time stamp.*

**Load QR** reads a QR code made by Fence!. The app asks where to read it from:

![QR source](screenshots/15_LoadQRsource.png)
*Figure 11 — Camera or Gallery.*

- **Camera** scans the code on another phone's screen (the app asks for camera permission the first time).
- **Gallery** reads a code from a picture, for example a screenshot received by a messaging app.

### 5.2 CSV Files

**Save CSV** lets you choose a folder and suggests a file name with the date and time. CSV files open in any spreadsheet app:

![CSV in a spreadsheet](screenshots/16_CSVexample.png)
*Figure 12 — A pool CSV file opened in a spreadsheet.*

The `P` column is saved for documentation; when a pool file is loaded back, positions are recalculated from the bouts.

| Page | Suggested file name | Can be loaded on |
|---|---|---|
| Pool | `BoutRounds_1R_YYYYMMDD_hh.mm.ss.csv` | Pool page, Merged page |
| Merged | `MergedRanking_YYYYMMDD_hh.mm.ss.csv` | Merged page |
| KO | `KO_results_YYYYMMDD_hh.mm.ss.csv` (includes the format) | KO page |
| Final | `Final_Rankings.csv` | — (for printing or spreadsheets) |

> Do not use commas in names: CSV files use commas to separate columns.

## 6. Correcting Mistakes

| Situation | What to do |
|---|---|
| A pool result was wrong, the KO has not started | Correct it on the pool page, then press **RELOAD Rounds** on Merged and **RELOAD** on KO |
| A pool result was wrong, the KO is running | Reloading the KO clears its results. Save the KO first (Save CSV or a screenshot), reload, and enter the KO results again |
| A KO result was wrong | Tap the box and enter the right score; the following bouts are updated |
| A fencer withdraws before the KO | Clear their name on the Merged page, then press **RELOAD** on the KO page |
| A name is misspelled | Pool: overwrite the name. KO: tap the name in the score popup |
| The app crashed | Do **not** re-enter data. Use **RESTORE crash** (pool Help) or **RESTORE** (Merged, KO) |

## 7. Reference

### 7.1 Pool Page

| Element | Tap | Long-press |
|---|---|---|
| `Round Nr: 1` header | Choose the number of pool pages (Appendix A) | Same |
| Other headers (except `P`) | Show the pool QR code | — |
| `Nr` cell | Show the next bouts | Top half: remove the last row; bottom half: add a row |
| Name cell | Edit the name | Sort by name (A–Z / Z–A) |
| Bout cell | Enter the scores | — |
| `V`, `->`, `<-`, `I`, `%` cells | Change the color theme | — |
| `P` cell / `P` header | Open Help (cells only) | Sort by position |

### 7.2 Merged Page

| Button | Action |
|---|---|
| **RELOAD Rounds** | Build the table from the pool page(s) |
| **Load CSV** / **Load QR** | Replace the table with a saved pool or Merged table |
| **Add CSV** / **Add QR** | Add another pool to the table (Appendix A) |
| **Save CSV** / **Make QR** | Export the ranking table (totals only) |
| **RESTORE** | Reload the table from its automatic backup |

Tap a value to edit it; `Grp` and `FinalPos` are calculated and cannot be edited. Long-press `Nr` in the bottom/top half to add/remove a row.

### 7.3 KO Page

| Element | Action |
|---|---|
| Black format button | Choose the KO format (rebuilds the KO) |
| **RELOAD** | Rebuild the KO from the Merged page (asks for confirmation; clears results) |
| **Load CSV** / **Load QR** | Load a saved KO, including its format and results |
| **Save CSV** / **Make QR** | Save or share the KO |
| **RESTORE** | Reload the KO from its automatic backup |
| Bout box | Enter the scores; tap a name in the popup to rename the fencer |

### 7.4 Backups, Crashes, and QUIT

- Every change on the pool, Merged, and KO pages is backed up immediately inside the app.
- Reopening the app resumes the session, including the KO format and results.
- After a crash the app shows *"App crashed last time"* and restores the backups. If something is missing, use **RESTORE crash** (pool Help) or **RESTORE** (Merged, KO). **Do not re-enter data before restoring**, or the backup will be overwritten.
- **QUIT** deletes all backups; save files first.

## 8. Troubleshooting and FAQ

| Problem | Solution |
|---|---|
| Tapping a bout cell does nothing | Both fencers need a name |
| A result disappeared after entering it | The two scores were equal; enter different scores |
| "Upcoming bouts only available for 4-12 participants" | Next bouts are suggested only for pools of 4 to 12 named fencers |
| "Import not done: this data comes from the Merged page" | Load Merged files on the Merged page, not on the pool page |
| The KO is empty | Press **RELOAD Rounds** on Merged first, then **RELOAD** on the KO page |
| KO results were lost | Changing the format or RELOAD rebuilds the KO; load a saved KO if you have one |
| Mix-Rounds formats are grayed out | They need several separate pools (Appendix B) |
| "Same participant in distinct groups: MERGED" | Only with several pools or rounds; see Appendix A.4 |
| The QR code cannot be read | Increase the screen brightness, hold the camera steady, or use a screenshot with Gallery |

## 9. App Icons

<table class="icons">
<tr>
<td><img src="icon_img/fencer.jpg" alt="Release icon" width="150"></td>
<td><img src="icon_img/fencer_DevRel.jpg" alt="Development icon" width="150"></td>
</tr>
<tr>
<td><b>Release version</b><br>blue background</td>
<td><b>Development / test version</b><br>red background</td>
</tr>
</table>

The release app is called **Fence!** and uses the blue icon. Test builds use the red icon and can be installed next to the release version.

## 10. License, Links, and Contact

- **License**: GNU General Public License v3.0 or later — free to use, study, share, and modify (<https://www.gnu.org/licenses/gpl-3.0.en.html>).
- **F-Droid**: <https://f-droid.org/packages/com.fencing.scores/>
- **Source code and releases**: <https://github.com/leodp/Fencing_scores>
- **Video walk-through**: <https://youtu.be/ATKSMz1K58s>
- **Report a bug**: <https://github.com/leodp/Fencing_scores/issues>
- **Contact**: leodp@yahoo.com

## Appendix A: Several Pools, Rounds, and Devices

This appendix is for events with **more than one pool**, with **repeated rounds**, or with pools fenced on **different devices**. All these results are combined on the Merged page before the KO.

### A.1 Pool Pages

Tap the header cell **`Round Nr: 1`** and choose how many pool pages you need (1 to 5):

![Rounds number popup](screenshots/06_PoolsNr.jpg)
*Figure 13 — Choosing the number of pool pages.*

New pages (Round 2, Round 3, …) appear after Round 1. Each page is independent: its own fencers, bouts, and colors, and its own Save/Load in Help. Use them for:

- **separate pools**: different fencers on each page (Pool A on Round 1, Pool B on Round 2, …);
- **repeated rounds**: the same fencers meet again on another page.

Reducing the number of pages removes the last pages and their data; save them first if needed. New pages start empty.

### A.2 Several Pools on One Device

1. Set one pool page per pool and fence each pool on its page.
2. On Merged, press **RELOAD Rounds**. Each pool becomes its own **group** (A, B, …):

![Merged page with two groups](screenshots/07_Merged.jpg)
*Figure 14 — Two pools merged: P inside each pool, FinalPos overall.*

- `P` is the position **inside each pool**, so there are several fencers with `P` = 1.
- `FinalPos` ranks **everyone together**; `#` (bouts fenced) lets pools of different sizes be compared fairly through `%`.
- Long-press `Grp` (or tap its header) to sort the table by pool.

Then continue with the KO as in [Step 6](#step-6-prepare-the-ko). With several pools you can also use the Mixed KO of [Appendix B](#appendix-b-mixed-ko-mix-rounds).

### A.3 Pools Fenced on Several Devices

When each pool has its own referee and phone:

1. Each referee runs their pool on **Round 1** of their own device.
2. When a pool is finished, the referee opens Help and taps **Make QR** (or **Save CSV** and sends the file).
3. On the main device, go to **Merged**:
    - for the **first** pool, tap **Load QR** (or **Load CSV**): this **replaces** the table;
    - for **each other** pool, tap **Add QR** (or **Add CSV**): this **adds** it to the table.
4. Check that each pool appears as its own group (A, B, …), then continue with the KO.

> **Tips**
>
> - Add each pool **only once**: adding the same pool twice counts its bouts twice. If that happens, start again with **Load** for the first pool.
> - **RELOAD Rounds** uses only this device's pool pages and discards the pools added from other devices. After a RELOAD, add the other pools again.
> - The main device can also fence a pool itself: RELOAD Rounds first, then Add the pools of the other devices.
> - Merged tables from other devices can also be added; they contain totals per fencer, not individual bouts.

### A.4 Repeated Rounds and Overlapping Pools

To let the same fencers meet twice or more, set several pool pages and enter **the same names** on each page. **RELOAD Rounds** recognizes identical lists of fencers and **adds up** all their bouts into one group; `%` is calculated over all bouts fenced.

The app compares the list of names of every pool, both with RELOAD Rounds and with Add:

| Pools compared | Result on Merged |
|---|---|
| Exactly the same fencers | Bouts added up in one group |
| Completely different fencers | Separate groups (A, B, …) |
| Only some fencers in common | Everything merged into one group, all `P` set to 0, message *"Same participant in distinct groups: MERGED"* |

The last case happens, for example, when a fencer moves to another pool or a name is spelled differently on two pages. The overall ranking (`FinalPos`) still works, but the Mixed KO becomes unavailable. Check the spelling of the names if the message is unexpected.

## Appendix B: Mixed KO (Mix-Rounds)

Mix-Rounds builds the KO from **pool positions** instead of the overall ranking, and keeps fencers from the same pool apart for as long as possible. It needs **two or more separate pools** on the Merged page (Appendix A).

1. Fence the pools and build the Merged page (RELOAD Rounds, or Load + Add from several devices). Check that each pool is its own group with its own `P` values.
2. On the KO page, choose a Mix-Rounds format:
    - **1:1 2:2 3:3** — one table per pool position: all pool winners, all second places, …;
    - **1-2:1-2 3-4:3-4** — pool positions 1–2 together, 3–4 together, …;
    - **1-4:1-4 5-8:5-8** — pool positions 1–4 together, 5–8 together, ….
3. Fence each table. The first table decides the top places, the next one the following places, and so on.

![Mix-Rounds](screenshots/12_KOmixed.png)
*Figure 15 — Mix-Rounds 1-4:1-4 with two pools of 8.*

Labels such as `A1` or `B4` mean "pool A, position 1" and "pool B, position 4". In the first round, the best of one pool meets lower-placed fencers of the other pool, and fencers from the same pool cannot meet early. If a table is not full, the best fencers get the byes (`A5 ARNE Vs EMPTY 15:0`).

> **When is Mix-Rounds unavailable?** The formats are grayed out if the Merged page does not contain separate pools (at least two fencers with `P` = 1). This happens with a single pool, or when the pools were merged into one group (A.4). Fencers with `P` = 0 are left out of Mix-Rounds tables.
