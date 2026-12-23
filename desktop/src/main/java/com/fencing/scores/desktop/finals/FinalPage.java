package com.fencing.scores.desktop.finals;

import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.desktop.actions.DesktopActions;
import com.fencing.scores.desktop.platform.DesktopPaths;
import com.fencing.scores.desktop.shared.DesktopStore;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class FinalPage {
    private final Window owner;
    private final DesktopStore store;
    private final GridPane table = new GridPane();
    private final ScrollPane root = new ScrollPane(table);

    public FinalPage(Window owner, DesktopStore store) {
        this.owner = owner;
        this.store = store;
        table.setHgap(0);
        table.setVgap(0);
        table.setPadding(new Insets(10));
        root.setPannable(true);
        root.setFitToWidth(true);
        store.finalRankings().addListener(
                (javafx.collections.ListChangeListener<String>) change -> render());
        store.mergedRows().addListener(
                (javafx.collections.ListChangeListener<MergedRow>) change -> render());
        render();
    }

    public Node node() {
        return root;
    }

    public boolean handle(DesktopActions.Action action) {
        try {
            return switch (action.id()) {
                case SAVE_CSV -> save();
                case MAKE_QR -> {
                    info("Final QR", "The final ranking QR will be added to the shared QR export service.");
                    yield true;
                }
                case HELP -> {
                    info("Final Help",
                            "Final rankings are updated by KO and fall back to Merged FinalPos.");
                    yield true;
                }
                default -> false;
            };
        } catch (Exception error) {
            error(error.getMessage());
            return true;
        }
    }

    private List<String> rankings() {
        if (!store.finalRankings().isEmpty()) return new ArrayList<>(store.finalRankings());
        List<MergedRow> rows = new ArrayList<>(store.mergedRows());
        rows.sort(Comparator.comparingInt(row ->
                row.finalPos == null ? Integer.MAX_VALUE : row.finalPos));
        return rows.stream().map(row -> row.name).toList();
    }

    private void render() {
        table.getChildren().clear();
        table.add(cell("P", "#A0A0A0", "white", 100), 0, 0);
        table.add(cell("Name", "#A0A0A0", "white", 420), 1, 0);
        List<String> rankings = rankings();
        for (int i = 0; i < rankings.size(); i++) {
            String background = i == 0 ? "#FFD700"
                    : i == 1 ? "#C0C0C0"
                    : i == 2 ? "#CD7F32"
                    : "#FFFFFF";
            String foreground = i == 2 ? "white" : "black";
            table.add(cell(Integer.toString(i + 1), background, foreground, 100), 0, i + 1);
            Button name = cell(rankings.get(i), background, foreground, 420);
            name.setBackground(new Background(new BackgroundFill(
                    Color.web(background),
                    new CornerRadii(8), Insets.EMPTY)));
            table.add(name, 1, i + 1);
        }
    }

    private boolean save() throws Exception {
        FileChooser chooser = new FileChooser();
        chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
        chooser.setInitialFileName("Final_Rankings.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        java.io.File selected = chooser.showSaveDialog(owner);
        if (selected == null) return true;
        DesktopPaths.rememberDataDirectory(selected.toPath().getParent());
        StringBuilder csv = new StringBuilder("P,Name\n");
        List<String> rankings = rankings();
        for (int i = 0; i < rankings.size(); i++) {
            csv.append(i + 1).append(',').append(rankings.get(i)).append('\n');
        }
        Files.writeString(selected.toPath(), csv);
        return true;
    }

    private Button cell(String text, String background, String foreground) {
        return cell(text, background, foreground, 100);
    }

    private Button cell(String text, String background, String foreground, double width) {
        Button button = new Button(text);
        button.setMinSize(width, 48);
        button.setPrefSize(width, 48);
        button.setMaxSize(width, 48);
        button.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;"
                + " -fx-background-color: " + background
                + "; -fx-text-fill: " + foreground
                + "; -fx-background-radius: 0; -fx-border-color: black;");
        return button;
    }

    private void info(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void error(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.showAndWait();
    }
}
