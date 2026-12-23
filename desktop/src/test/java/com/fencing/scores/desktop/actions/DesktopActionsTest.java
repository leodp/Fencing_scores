package com.fencing.scores.desktop.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DesktopActionsTest {
    @Test
    void arrowKeysMapToSweepActions() {
        assertEquals(DesktopActions.Id.SWEEP_PREVIOUS_PAGE,
                DesktopActions.findByKey("LEFT", false, false, false).orElseThrow().id());
        assertEquals(DesktopActions.Id.SWEEP_NEXT_PAGE,
                DesktopActions.findByKey("RIGHT", false, false, false).orElseThrow().id());
    }

    @Test
    void modifiersDistinguishKeyboardShortcuts() {
        assertTrue(DesktopActions.findByKey("S", true, false, false).isPresent());
        assertTrue(DesktopActions.findByKey("S", false, false, false).isEmpty());
    }

    @Test
    void catalogKeepsEveryActionInOneList() {
        assertEquals(DesktopActions.Id.values().length, DesktopActions.all().size());
    }

    @Test
    void pagesExposeDifferentActionSets() {
        assertEquals(
                java.util.List.of(
                        DesktopActions.Id.LOAD_CSV, DesktopActions.Id.LOAD_QR,
                        DesktopActions.Id.SAVE_CSV, DesktopActions.Id.MAKE_QR,
                        DesktopActions.Id.RESTORE, DesktopActions.Id.HELP,
                        DesktopActions.Id.QUIT),
                DesktopActions.forPage(DesktopActions.Page.ROUNDS).stream()
                        .map(DesktopActions.Action::id).toList());
        assertEquals(
                java.util.List.of(DesktopActions.Id.SAVE_CSV, DesktopActions.Id.QUIT),
                DesktopActions.forPage(DesktopActions.Page.FINAL).stream()
                        .map(DesktopActions.Action::id).toList());
        for (DesktopActions.Page page : DesktopActions.Page.values()) {
            java.util.List<DesktopActions.Action> actions = DesktopActions.forPage(page);
            assertEquals(DesktopActions.Id.QUIT,
                    actions.get(actions.size() - 1).id());
        }
    }

    @Test
    void roundsHelpAndRestoreHaveFunctionKeys() {
        assertEquals(DesktopActions.Id.HELP,
                DesktopActions.findByKey("F1", false, false, false).orElseThrow().id());
        assertEquals(DesktopActions.Id.RESTORE,
                DesktopActions.findByKey("F5", false, false, false).orElseThrow().id());
    }
}
