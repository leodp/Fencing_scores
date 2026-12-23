# Desktop Implementation Notes

## Goal

Build Windows and Linux front ends on the shared, Android-independent `core` packages. Desktop UI
code should reuse common actions, session data, ranking logic, and file formats rather than copying
Android fragment logic.

## Implemented

- JavaFX module for Windows and Linux.
- Window sized to the primary display's usable visual bounds.
- Reusable action catalog and keyboard bindings.
- Page-specific action controls.
- Rounds participant matrix based on the Android row layout:
  - `Nr`, name, bout columns, `V`, `→`, `←`, `I`, `%`, `P`.
  - One score per mirrored matrix cell; wins are blue and losses are red.
  - Black diagonal cells.
  - Empty names cannot receive bout results.
  - Android-style 0–15 score selection.
  - Right-click a participant name to sort by name.
  - Right-click `P`, a P cell, or the P header to sort by ranking.
  - Right-click lower-half `Nr` cells to add a participant.
  - Right-click upper-half `Nr` cells to remove the last participant.
  - Inline result/stat columns instead of a separate ranking panel.
  - Click Nr to show the next unplayed bouts.
  - Click result-stat cells to cycle Android color pairs.
  - Click P cells for Help.
  - Automatic backup save, restore, crash marker, and clean-exit backup cleanup.
  - One to five independently stored rounds presented as populated Round 1…N tabs with a shared
    participant count.
  - CSV user import merges by participant name; backup restore replaces the active round.
  - QR payloads compatible with Android, generated as images and loaded from PNG/JPEG files.
  - QR loading can use available Windows/Linux cameras, with continuous preview and automatic stop
    after a valid Round QR is decoded. Image loading remains available as fallback.

## Current desktop limitations

- Merged, KO, and Final are still page placeholders.
- Mouse right-click is the desktop equivalent of Android long press.
- Camera scanning tries DirectShow and Media Foundation on Windows and V4L2 on Linux.
- The name field is directly editable rather than using the Android dialog.

## Porting order

1. Port Merged import/export and ranking.
2. Port KO generation, result entry, references, repechage, and ranking.
3. Port Final rankings.
4. Package with `jpackage` into Windows EXE/MSI and Linux DEB/RPM/application-image artifacts.

## Compatibility invariants

- Keep core matrix semantics: `[row][column]` is touches by the row fencer against the column fencer.
- Preserve `-1` as the internal unplayed value.
- Preserve Android backup and CSV formats.
- Preserve the QR payload as `Base64(GZIP(UTF-8 text))`.
- Keep UI actions in `DesktopActions` and platform-specific behavior behind interfaces.
