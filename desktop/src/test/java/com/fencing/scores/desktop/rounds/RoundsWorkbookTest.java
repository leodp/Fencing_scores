package com.fencing.scores.desktop.rounds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoundsWorkbookTest {
    @Test
    void disjointRoundParticipantsBecomeDistinctMergedGroups() {
        RoundsWorkbook workbook = new RoundsWorkbook(Path.of("build", "group-test"));
        workbook.setRoundCount(2);
        workbook.current().setName(0, "Alice");
        workbook.current().setName(1, "Bob");
        workbook.switchTo(2);
        workbook.current().setName(0, "Carla");
        workbook.current().setName(1, "Dina");

        List<String> groups = workbook.aggregateMergedRows().stream()
                .map(row -> row.group).distinct().toList();
        assertEquals(List.of("A", "B"), groups);
    }

    @Test
    void partiallyOverlappingRoundsCollapseToOneGroup() {
        RoundsWorkbook workbook = new RoundsWorkbook(Path.of("build", "group-test"));
        workbook.setRoundCount(2);
        workbook.current().setName(0, "Alice");
        workbook.current().setName(1, "Bob");
        workbook.switchTo(2);
        workbook.current().setName(0, "Alice");
        workbook.current().setName(1, "Carla");

        List<String> groups = workbook.aggregateMergedRows().stream()
                .map(row -> row.group).distinct().toList();
        assertEquals(List.of("A"), groups);
    }

    @Test
    void roundCountCanCreateAndRemoveIndependentRounds() {
        RoundsWorkbook workbook = new RoundsWorkbook(Path.of("build", "round-tabs-test"));
        workbook.setRoundCount(4);
        assertEquals(4, workbook.roundCount());
        workbook.switchTo(4);
        workbook.current().setName(0, "Round 4");
        assertEquals("Round 4", workbook.current().names()[0]);
        workbook.switchTo(1);
        assertEquals("", workbook.current().names()[0]);
        workbook.setRoundCount(2);
        assertEquals(2, workbook.roundCount());
        assertEquals(1, workbook.activeRound());
    }

    @Test
    void roundSwitchAndBackupRestoreKeepIndependentResults() throws Exception {
        Path directory = Files.createTempDirectory("fencing-rounds");
        try {
            RoundsWorkbook workbook = new RoundsWorkbook(directory);
            workbook.current().setName(0, "R1 Alice");
            workbook.current().setName(1, "R1 Bob");
            workbook.current().recordBout(0, 1, 15, 8);
            workbook.saveCurrentBackup();

            workbook.setRoundCount(2);
            workbook.switchTo(2);
            workbook.current().setName(0, "R2 Alice");
            workbook.saveCurrentBackup();

            RoundsWorkbook restored = new RoundsWorkbook(directory);
            assertEquals(2, restored.restoreAvailableBackups());
            assertEquals("R1 Alice", restored.current().names()[0]);
            restored.switchTo(2);
            assertEquals("R2 Alice", restored.current().names()[0]);
            assertTrue(restored.crashMarker().getParent().equals(directory));
        } finally {
            try (var paths = Files.walk(directory)) {
                paths.sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try { Files.deleteIfExists(path); } catch (Exception ignored) {}
                        });
            }
        }
    }
}
