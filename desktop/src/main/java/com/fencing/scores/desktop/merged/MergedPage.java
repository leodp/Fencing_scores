package com.fencing.scores.desktop.merged;

import com.fencing.scores.core.io.MergedCsvCodec;
import com.fencing.scores.core.merged.MergedRanking;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.desktop.actions.DesktopActions;
import com.fencing.scores.desktop.platform.DesktopDiagnostics;
import com.fencing.scores.desktop.platform.DesktopPaths;
import com.fencing.scores.desktop.qr.CameraQrScanner;
import com.fencing.scores.desktop.shared.DesktopStore;
import com.fencing.scores.desktop.style.AndroidColors;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class MergedPage {
    private final Window owner;
    private final DesktopStore store;
    private final Supplier<List<MergedRow>> roundReload;
    private final GridPane table = new GridPane();
    private final ScrollPane root = new ScrollPane(table);

    public MergedPage(
            Window owner,
            DesktopStore store,
            Supplier<List<MergedRow>> roundReload) {
        this.owner = owner;
        this.store = store;
        this.roundReload = roundReload;
        table.setHgap(0);
        table.setVgap(0);
        table.setPadding(new Insets(8));
        root.setPannable(true);
        root.setFitToWidth(false);
        root.setFitToHeight(false);
        store.mergedRows().addListener(
                (javafx.collections.ListChangeListener<MergedRow>) change -> render());
        store.roundOneColorIndexProperty().addListener(
                (observable, oldValue, newValue) -> render());
        restore();
        render();
    }

    public Node node() {
        return root;
    }

    public boolean handle(DesktopActions.Action action) {
        try {
            return switch (action.id()) {
                case RELOAD -> reloadRounds();
                case LOAD_CSV -> loadCsv(false);
                case ADD_CSV -> loadCsv(true);
                case SAVE_CSV -> saveCsv();
                case LOAD_QR -> loadQr();
                case ADD_QR -> addQr();
                case MAKE_QR -> makeQr();
                case RESTORE -> {
                    restore();
                    yield true;
                }
                case HELP -> {
                    info("Merged Help", """
                            Load or add Round/Merged CSV data.
                            RELOAD aggregates all current Round tabs.
                            Click Grp to edit a participant group.
                            Click P or Grp headers to sort.
                            Save CSV and Make QR preserve FinalPos values.
                            """);
                    yield true;
                }
                default -> false;
            };
        } catch (Exception error) {
            DesktopDiagnostics.error("MergedPage", action.id().name(), error);
            error(error.getMessage());
            return true;
        }
    }

    private boolean reloadRounds() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Replace current Merged edits with all Round pages?",
                ButtonType.CANCEL, ButtonType.OK);
        confirm.initOwner(owner);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return true;
        List<MergedRow> loaded = calculateFinalPositions(roundReload.get());
        store.setMergedRows(loaded);
        return true;
    }

    private boolean loadCsv(boolean add) {
        FileChooser chooser = csvChooser("Load Merged CSV");
        java.io.File selected = chooser.showOpenDialog(owner);
        if (selected == null) return true;
        List<MergedRow> loaded = MergedCsvCodec.parse(read(selected.toPath()));
        if (loaded.isEmpty()) throw new IllegalArgumentException("Not a valid Merged CSV.");
        List<MergedRow> result = new ArrayList<>();
        if (add) result.addAll(store.mergedRows());
        for (MergedRow row : loaded) {
            if (result.stream().noneMatch(existing -> existing.name.equals(row.name))) {
                result.add(row);
            }
        }
        store.setMergedRows(calculateFinalPositions(result));
        return true;
    }

    private boolean saveCsv() {
        FileChooser chooser = csvChooser("Save Merged CSV");
        chooser.setInitialFileName("MergedRanking.csv");
        java.io.File selected = chooser.showSaveDialog(owner);
        if (selected == null) return true;
        DesktopPaths.rememberDataDirectory(selected.toPath().getParent());
        try {
            Files.writeString(selected.toPath(), MergedCsvCodec.encode(store.mergedRows()));
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
        return true;
    }

    private boolean makeQr() {
        MergedQrService.show(owner, store.mergedRows());
        return true;
    }

    private boolean loadQr() {
        List<MergedRow> rows = MergedQrService.load(owner);
        if (rows != null) store.setMergedRows(calculateFinalPositions(rows));
        return true;
    }

    private boolean addQr() {
        List<MergedRow> loaded = MergedQrService.load(owner);
        if (loaded == null) return true;
        List<MergedRow> result = new ArrayList<>(store.mergedRows());
        for (MergedRow row : loaded) {
            if (result.stream().noneMatch(existing -> existing.name.equals(row.name))) result.add(row);
        }
        store.setMergedRows(calculateFinalPositions(result));
        return true;
    }

    private void restore() {
        if (!Files.isRegularFile(store.mergedBackup())) return;
        List<MergedRow> restored = MergedCsvCodec.parse(read(store.mergedBackup()));
        if (!restored.isEmpty()) store.mergedRows().setAll(restored);
    }

    private String read(java.nio.file.Path path) {
        try {
            return Files.readString(path);
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    private List<MergedRow> calculateFinalPositions(List<MergedRow> input) {
        List<MergedRanking.Standing> standings = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            MergedRow row = input.get(i);
            standings.add(new MergedRanking.Standing(
                    i, row.percent, row.index, row.given, row.received));
        }
        int[] pPositions = MergedRanking.performancePositions(standings);
        int[] finalPositions = MergedRanking.finalPositions(standings, new java.util.Random());
        List<MergedRow> result = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            MergedRow row = input.get(i);
            result.add(new MergedRow(
                    row.nr, row.name, row.matches, row.victories,
                    row.given, row.received, row.index, row.percent,
                    pPositions[i], row.group, finalPositions[i]));
        }
        return result;
    }

    private void render() {
        table.getChildren().clear();
        String[] headers = {"Nr", "Name", "#", "V", "→", "←", "I", "%", "P", "Grp", "FinalPos"};
        double[] widths = {58, 240, 58, 70, 78, 78, 78, 78, 68, 90, 100};
        for (int i = 0; i < headers.length; i++) {
            Button header = cell(headers[i], "#A0A0A0", "white", widths[i]);
            int column = i;
            header.setOnAction(event -> sort(column));
            table.add(header, i, 0);
        }
        for (int row = 0; row < store.mergedRows().size(); row++) {
            MergedRow data = store.mergedRows().get(row);
            String[] values = {
                Integer.toString(data.nr), data.name, Integer.toString(data.matches),
                Integer.toString(data.victories), Integer.toString(data.given),
                Integer.toString(data.received), Integer.toString(data.index),
                Integer.toString(data.percent), Integer.toString(data.p),
                data.group, data.finalPos == null ? "" : Integer.toString(data.finalPos)
            };
            for (int column = 0; column < values.length; column++) {
                String[] colors = AndroidColors.RESULT_PAIRS[store.roundOneColorIndex()];
                String background = column >= 2 && column <= 8 ? colors[0]
                        : column >= 9 ? colors[1] : AndroidColors.HEADER_GRAY;
                Button cell = cell(values[column], background, "black", widths[column]);
                if (column == 9) {
                    int index = row;
                    cell.setOnAction(event -> editGroup(index));
                }
                table.add(cell, column, row + 1);
            }
        }
    }

    private void editGroup(int index) {
        TextInputDialog dialog = new TextInputDialog(store.mergedRows().get(index).group);
        dialog.initOwner(owner);
        dialog.setTitle("Edit group");
        dialog.setHeaderText(store.mergedRows().get(index).name);
        Optional<String> value = dialog.showAndWait();
        value.filter(group -> !group.isBlank()).ifPresent(group -> {
            List<MergedRow> rows = new ArrayList<>(store.mergedRows());
            MergedRow old = rows.get(index);
            rows.set(index, new MergedRow(old.nr, old.name, old.matches, old.victories,
                    old.given, old.received, old.index, old.percent, old.p,
                    group.trim(), old.finalPos));
            store.setMergedRows(rows);
        });
    }

    private void sort(int column) {
        List<MergedRow> rows = new ArrayList<>(store.mergedRows());
        Comparator<MergedRow> comparator = switch (column) {
            case 1 -> Comparator.comparing(row -> row.name.toLowerCase());
            case 8 -> Comparator.comparingInt((MergedRow row) -> row.p);
            case 9 -> Comparator.comparing(row -> row.group);
            case 10 -> Comparator.comparingInt(row -> row.finalPos == null
                    ? Integer.MAX_VALUE : row.finalPos);
            default -> Comparator.comparingInt(row -> row.nr);
        };
        rows.sort(comparator);
        store.mergedRows().setAll(rows);
    }

    private Button cell(String text, String background, String foreground) {
        return cell(text, background, foreground, 72);
    }

    private Button cell(String text, String background, String foreground, double width) {
        Button button = new Button(text);
        button.setMinSize(width, 46);
        button.setPrefSize(width, 46);
        button.setMaxSize(width, 46);
        button.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; "
                + "-fx-background-color: " + background + "; "
                + "-fx-text-fill: " + foreground + "; "
                + "-fx-background-radius: 0; -fx-border-color: black;");
        return button;
    }

    private FileChooser csvChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        return chooser;
    }

    private void info(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, content, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void error(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
