package com.fencing.scores.desktop.actions;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class DesktopActions {
    private DesktopActions() {}

    public enum Id {
        SWEEP_PREVIOUS_PAGE,
        SWEEP_NEXT_PAGE,
        MOVE_SELECTION_UP,
        MOVE_SELECTION_DOWN,
        CONFIRM,
        CANCEL,
        LOAD_CSV,
        ADD_CSV,
        SAVE_CSV,
        MAKE_QR,
        LOAD_QR,
        ADD_QR,
        RESTORE,
        RELOAD,
        REPLACE,
        RESET,
        HELP,
        QUIT
    }

    public enum Page {
        ROUNDS,
        MERGED,
        KO,
        FINAL
    }

    public record Key(String key, boolean control, boolean alt, boolean shift) {
        public boolean matches(String candidate, boolean ctrl, boolean option, boolean shifted) {
            return key.equalsIgnoreCase(candidate)
                    && control == ctrl
                    && alt == option
                    && shift == shifted;
        }
    }

    public record Action(
            Id id,
            String label,
            String description,
            List<Key> keys,
            Set<Page> pages) {
        public boolean appliesTo(Page page) {
            return pages.contains(page);
        }
    }

    private static Action action(
            Id id,
            String label,
            String description,
            List<Key> keys,
            Page... pages) {
        return new Action(id, label, description, keys, Set.of(pages));
    }

    private static final List<Action> ACTIONS = List.of(
            action(Id.SWEEP_PREVIOUS_PAGE, "Previous page",
                    "Sweep right or press Left to move to the previous page",
                    List.of(new Key("LEFT", false, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL),
            action(Id.SWEEP_NEXT_PAGE, "Next page",
                    "Sweep left or press Right to move to the next page",
                    List.of(new Key("RIGHT", false, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL),
            action(Id.MOVE_SELECTION_UP, "Move up",
                    "Move the active selection up",
                    List.of(new Key("UP", false, false, false))),
            action(Id.MOVE_SELECTION_DOWN, "Move down",
                    "Move the active selection down",
                    List.of(new Key("DOWN", false, false, false))),
            action(Id.CONFIRM, "Confirm",
                    "Confirm the active control",
                    List.of(new Key("ENTER", false, false, false))),
            action(Id.CANCEL, "Cancel",
                    "Cancel the active popup or return to the previous state",
                    List.of(new Key("ESCAPE", false, false, false))),
            action(Id.LOAD_CSV, "Load CSV",
                    "Load a tournament CSV file",
                    List.of(new Key("O", true, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO),
            action(Id.ADD_CSV, "Add CSV",
                    "Merge another CSV into the active table",
                    List.of(new Key("A", true, false, true)),
                    Page.MERGED),
            action(Id.SAVE_CSV, "Save CSV",
                    "Save the active tournament page",
                    List.of(new Key("S", true, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL),
            action(Id.MAKE_QR, "Make QR",
                    "Generate a QR code from the active page",
                    List.of(new Key("Q", true, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL),
            action(Id.LOAD_QR, "Load QR",
                    "Load tournament data from a QR image or camera",
                    List.of(new Key("R", true, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO),
            action(Id.ADD_QR, "Add QR",
                    "Merge QR data into the active table",
                    List.of(new Key("R", true, false, true)),
                    Page.MERGED),
            action(Id.RESTORE, "Restore",
                    "Restore the active round from its private backup",
                    List.of(new Key("F5", false, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO),
            action(Id.RELOAD, "RELOAD",
                    "Reload data from preceding pages",
                    List.of(new Key("L", true, false, false)),
                    Page.MERGED, Page.KO),
            action(Id.REPLACE, "Load CSV",
                    "Replace the active table or bracket",
                    List.of(new Key("E", true, false, false)),
                    Page.KO),
            action(Id.RESET, "Reset",
                    "Reset the active result or confirmation",
                    List.of(new Key("DELETE", false, false, false)),
                    Page.ROUNDS, Page.KO),
            action(Id.HELP, "Help",
                    "Show interaction help for the active page",
                    List.of(new Key("F1", false, false, false)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL),
            action(Id.QUIT, "Quit",
                    "Close the desktop application",
                    List.of(new Key("Q", true, false, true)),
                    Page.ROUNDS, Page.MERGED, Page.KO, Page.FINAL));

    public static List<Action> all() {
        return ACTIONS;
    }

    public static List<Action> forPage(Page page) {
        List<Id> order = switch (page) {
            case ROUNDS -> List.of(
                    Id.LOAD_CSV, Id.LOAD_QR, Id.SAVE_CSV, Id.MAKE_QR,
                    Id.RESTORE, Id.HELP, Id.QUIT);
            case MERGED -> List.of(
                    Id.RELOAD, Id.LOAD_CSV, Id.LOAD_QR, Id.ADD_CSV, Id.ADD_QR,
                    Id.SAVE_CSV, Id.MAKE_QR, Id.RESTORE, Id.QUIT);
            case KO -> List.of(
                    Id.RELOAD, Id.REPLACE, Id.LOAD_QR, Id.SAVE_CSV, Id.MAKE_QR,
                    Id.RESTORE, Id.QUIT);
            case FINAL -> List.of(
                    Id.SAVE_CSV, Id.QUIT);
        };
        return order.stream()
                .map(id -> ACTIONS.stream()
                        .filter(action -> action.id() == id && action.appliesTo(page))
                        .findFirst().orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    public static Optional<Action> findByKey(
            String key, boolean control, boolean alt, boolean shift) {
        return ACTIONS.stream()
                .filter(action -> action.keys().stream()
                        .anyMatch(binding -> binding.matches(key, control, alt, shift)))
                .findFirst();
    }
}
