package com.fencing.scores.desktop.rounds;

import com.fencing.scores.desktop.actions.DesktopActions;
import com.fencing.scores.desktop.qr.CameraQrScanner;
import com.fencing.scores.desktop.platform.DesktopDiagnostics;
import com.fencing.scores.desktop.platform.DesktopPaths;
import com.fencing.scores.desktop.style.AndroidColors;
import com.fencing.scores.desktop.shared.DesktopStore;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Screen;
import javafx.animation.PauseTransition;
import javafx.util.Duration;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class RoundsPage {
    private static final String[][] RESULT_COLORS = AndroidColors.RESULT_PAIRS;

    private final RoundsWorkbook workbook;
    private final DesktopStore store;
    private final BorderPane root = new BorderPane();
    private final TabPane roundTabs = new TabPane();
    private final Spinner<Integer> roundCount = new Spinner<>(1, 5, 1);
    private final Window owner;
    private Runnable quitAction = () -> {};
    private boolean updatingControls;
    private boolean nameSortAscending = true;
    private boolean positionSortAscending = true;
    private final PauseTransition resizeDebounce = new PauseTransition(Duration.millis(80));

    public RoundsPage(Window owner, DesktopStore store) {
        this.owner = owner;
        this.store = store;
        workbook = new RoundsWorkbook(DesktopPaths.appStateDirectory());
        DesktopDiagnostics.info("RoundsPage", "Opening Rounds desktop page");
        root.setPadding(new Insets(8));
        root.setMinSize(0, 0);
        root.setTop(createRoundControls());
        root.setCenter(roundTabs);
        roundTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        resizeDebounce.setOnFinished(event -> ensureSelectedRoundContent());
        root.widthProperty().addListener((observable, oldValue, newValue) -> scheduleMatrixResize());
        root.heightProperty().addListener((observable, oldValue, newValue) -> scheduleMatrixResize());
        restoreAtStartup();
        refresh();
    }

    public Node node() {
        return root;
    }

    public RoundsWorkbook workbook() {
        return workbook;
    }

    public void cleanShutdown() throws IOException {
        workbook.saveAllBackups();
        workbook.markCleanExit();
        workbook.clearAllBackups();
    }

    public void setQuitAction(Runnable quitAction) {
        this.quitAction = quitAction;
    }

    public boolean handle(DesktopActions.Action action) {
        try {
            return switch (action.id()) {
                case LOAD_CSV -> loadCsv();
                case SAVE_CSV -> saveCsv();
                case MAKE_QR -> makeQr();
                case LOAD_QR -> loadQr();
                case RESTORE -> restoreCurrent();
                case RESET -> reset();
                case HELP -> {
                    showHelp();
                    yield true;
                }
                case QUIT -> {
                    quitAction.run();
                    yield true;
                }
                default -> false;
            };
        } catch (Exception error) {
            showError(error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
            return true;
        }
    }

    private HBox createRoundControls() {
        roundTabs.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldTab, newTab) -> {
                    if (updatingControls || newTab == null) return;
                    Integer round = (Integer) newTab.getUserData();
                    persistCurrent();
                    workbook.switchTo(round);
                    ensureSelectedRoundContent();
                });
        roundCount.setEditable(false);
        Button applyCount = new Button("Set rounds");
        applyCount.setOnAction(event -> changeRoundCount(roundCount.getValue()));
        Label countLabel = new Label("Number of rounds:");
        HBox controls = new HBox(10, countLabel, roundCount, applyCount);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.setPadding(new Insets(0, 0, 8, 0));
        return controls;
    }

    private void refreshRoundControls() {
        updatingControls = true;
        try {
            int active = workbook.activeRound();
            roundCount.getValueFactory().setValue(workbook.roundCount());
            int previousActive = active;
            roundTabs.getTabs().clear();
            for (int round = 1; round <= workbook.roundCount(); round++) {
                Tab tab = new Tab("Round " + round);
                tab.setUserData(round);
                roundTabs.getTabs().add(tab);
            }
            if (!roundTabs.getTabs().isEmpty()) {
                roundTabs.getSelectionModel().select(
                        Math.max(0, Math.min(previousActive - 1, roundTabs.getTabs().size() - 1)));
            }
            ensureSelectedRoundContent();
        } finally {
            updatingControls = false;
        }
    }

    private void changeRoundCount(int count) {
        int oldCount = workbook.roundCount();
        persistCurrent();
        workbook.setRoundCount(count);
        try {
            workbook.cleanBackupsAfterRoundCountChange(oldCount);
            workbook.saveAllBackups();
        } catch (IOException error) {
            showError("Cannot update round backups: " + error.getMessage());
        }
        refresh();
    }

    private void refresh() {
        refreshRoundControls();
    }

    private void scheduleMatrixResize() {
        if (updatingControls || root.getWidth() <= 0 || root.getHeight() <= 0) return;
        resizeDebounce.playFromStart();
    }

    private void ensureSelectedRoundContent() {
        Tab selected = roundTabs.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        Integer round = (Integer) selected.getUserData();
        workbook.switchTo(round);
        selected.setContent(createMatrix());
    }

    private ScrollPane createMatrix() {
        RoundSession session = workbook.current();
        MatrixMetrics metrics = matrixMetrics(session.size());
        GridPane grid = new GridPane();
        grid.setHgap(0);
        grid.setVgap(0);
        grid.setPadding(new Insets(8));
        grid.setStyle("-fx-background-color: white;");

        grid.add(headerButton("Nr"), 0, 0);
        Button roundHeader = headerButton("Round Nr: " + workbook.activeRound(), metrics);
        roundHeader.setPrefWidth(metrics.nameWidth());
        roundHeader.setMinWidth(metrics.nameWidth());
        roundHeader.setMaxWidth(metrics.nameWidth());
        roundHeader.setTooltip(new Tooltip("Click to choose 1–5 rounds"));
        roundHeader.setOnAction(event -> chooseRoundCount());
        grid.add(roundHeader, 1, 0);
        for (int opponent = 0; opponent < session.size(); opponent++) {
            grid.add(headerButton(Integer.toString(opponent + 1)), opponent + 2, 0);
        }
        String[] statHeaders = {"V", "→", "←", "I", "%", "P"};
        for (int i = 0; i < statHeaders.length; i++) {
            Button header = headerButton(statHeaders[i]);
            if (i == statHeaders.length - 1) {
                header.setTooltip(new Tooltip("Right-click to sort by P"));
                header.setOnMouseClicked(event -> {
                    if (event.getButton() == MouseButton.SECONDARY) {
                        session.sortByPosition(positionSortAscending);
                        positionSortAscending = !positionSortAscending;
                        persistAndRefresh();
                    }
                });
            } else {
                header.setOnAction(event -> cycleColors());
            }
            grid.add(header, session.size() + 2 + i, 0);
        }

        String[] names = session.names();
        var ranking = session.rankingsByParticipant();
        boolean highlightMissing = session.shouldHighlightRemainingBouts();
        for (int fencer = 0; fencer < session.size(); fencer++) {
            int row = fencer;
            Button nr = cellButton(Integer.toString(row + 1), "#A0A0A0", "white");
            nr.setOnAction(event -> showUpcomingBouts());
            nr.setTooltip(new Tooltip(row < session.size() / 2
                    ? "Click: next bouts; right-click: remove participant"
                    : "Click: next bouts; right-click: add participant"));
            nr.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.SECONDARY) {
                    if (row < session.size() / 2) workbook.removeParticipant();
                    else workbook.addParticipant();
                    persistAndRefresh();
                }
            });
            grid.add(nr, 0, row + 1);

            TextField name = new TextField(names[row]);
            name.setPromptText("Enter name");
            name.setPrefWidth(metrics.nameWidth());
            name.setMinWidth(metrics.nameWidth());
            name.setMinHeight(metrics.cellHeight());
            name.setPrefHeight(metrics.cellHeight());
            name.setMaxHeight(metrics.cellHeight());
            name.setStyle("-fx-font-size: " + metrics.fontSize() + "px; -fx-font-weight: bold; "
                    + "-fx-background-color: #A0A0A0; -fx-text-fill: white; "
                    + "-fx-background-radius: 0; -fx-border-color: black; -fx-border-width: 1; "
                    + "-fx-padding: 0 6 0 6;");
            name.textProperty().addListener((observable, oldValue, newValue) -> {
                String previous = oldValue == null ? "" : oldValue.trim();
                String current = newValue == null ? "" : newValue.trim();
                if (!previous.isEmpty() && current.isEmpty()) {
                    workbook.clearParticipantAcrossRounds(row);
                } else {
                    session.setName(row, newValue);
                }
                persistCurrent();
                refreshStats();
            });
            name.setOnAction(event -> {
                session.setName(row, name.getText());
                persistAndRefresh();
                event.consume();
            });
            name.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.TAB && !event.isShiftDown()) {
                    session.setName(row, name.getText());
                    persistCurrent();
                    if (row + 1 < session.size()) {
                        javafx.application.Platform.runLater(() -> {
                            Node next = findNodeAtGridPosition(row + 2, 1);
                            if (next instanceof TextField nextName) {
                                nextName.requestFocus();
                                nextName.positionCaret(nextName.getText().length());
                            }
                        });
                    }
                }
            });
            name.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
                if (wasFocused && !isFocused) {
                    session.setName(row, name.getText());
                    persistCurrent();
                    refreshStats();
                }
            });
            name.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.SECONDARY) {
                    session.sortByName(nameSortAscending);
                    nameSortAscending = !nameSortAscending;
                    persistAndRefresh();
                }
            });
            name.setTooltip(new Tooltip("Right-click a name to sort by name"));
            grid.add(name, 1, row + 1);

            for (int opponent = 0; opponent < session.size(); opponent++) {
                int column = opponent;
                Button bout = cellButton("", "white", "black", metrics);
                if (row == column) {
                    bout.setText("X");
                    bout.setDisable(true);
                    bout.setStyle(bout.getStyle() + " -fx-background-color: black; -fx-opacity: 1;");
                } else {
                    int score = session.score(row, column);
                    int reverse = session.score(column, row);
                    boolean hasNames = !names[row].isBlank() && !names[column].isBlank();
                    boolean played = score >= 0 && reverse >= 0;
                    bout.setText(played ? Integer.toString(score) : "");
                    if (played) {
                        bout.setStyle(bout.getStyle() + " -fx-text-fill: "
                                + (score > reverse ? "#0000FF" : "#FF0000") + ";");
                    }
                    if (!hasNames) bout.setDisable(true);
                    if (highlightMissing && hasNames && !played) {
                        bout.setStyle(bout.getStyle() + " -fx-background-color: #B0B0B0;");
                    } else if (session.size() >= 7
                            && ((row + 1) % 5 == 0 || (column + 1) % 5 == 0)) {
                        bout.setStyle(bout.getStyle() + " -fx-background-color: #F5EFA8;");
                    }
                    bout.setOnAction(event -> editBout(row, column));
                }
                grid.add(bout, column + 2, row + 1);
            }

            RoundSession.RankingRow rank = ranking.get(row);
            String[] stats = rank == null
                    ? new String[] {"", "", "", "", "", ""}
                    : new String[] {
                            Integer.toString(rank.victories()),
                            Integer.toString(rank.given()),
                            Integer.toString(rank.received()),
                            Integer.toString(rank.index()),
                            rank.percent() + "%",
                            Integer.toString(rank.position())};
            for (int s = 0; s < stats.length; s++) {
                Button stat = cellButton(
                        stats[s],
                        RESULT_COLORS[session.colorCycleIndex()][s < 5 ? 0 : 1],
                        "black", metrics);
                if (s == 5) {
                    stat.setOnAction(event -> showHelp());
                    stat.setOnMouseClicked(event -> {
                        if (event.getButton() == MouseButton.SECONDARY) {
                            session.sortByPosition(positionSortAscending);
                            positionSortAscending = !positionSortAscending;
                            persistAndRefresh();
                        }
                    });
                } else {
                    stat.setOnAction(event -> cycleColors());
                }
                grid.add(stat, session.size() + 2 + s, row + 1);
            }
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToHeight(true);
        scroll.setFitToWidth(false);
        scroll.setPannable(true);
        return scroll;
    }

    private void editBout(int fencer, int opponent) {
        RoundSession session = workbook.current();
        String[] names = session.names();
        if (names[fencer].isBlank() || names[opponent].isBlank()) return;
        Optional<BoutScore> result = chooseScore(names[fencer], names[opponent]);
        if (result.isEmpty()) return;
        if (result.get().reset()) {
            session.clearBout(fencer, opponent);
            persistAndRefresh();
            return;
        }
        BoutScore score = result.get();
        if (score.first() == score.second()) {
            session.clearBout(fencer, opponent);
            persistAndRefresh();
            return;
        }
        session.recordBout(fencer, opponent, score.first(), score.second());
        persistAndRefresh();
    }

    private record BoutScore(int first, int second, boolean reset) {}

    private Optional<BoutScore> chooseScore(String firstName, String secondName) {
        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setAlwaysOnTop(true);
        dialog.setTitle(firstName + "      Vs " + secondName);
        GridPane scores = new GridPane();
        scores.setHgap(5);
        scores.setVgap(5);
        final int[] selected = {-1, -1};
        final boolean[] reset = {false};
        final StringBuilder keyboardScore = new StringBuilder();
        Label prompt = new Label("Score for " + firstName);
        prompt.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;");
        for (int score = 0; score <= 5; score++) {
            scores.add(scoreButton(score, prompt, firstName, secondName, selected, dialog),
                    score, 0);
        }
        for (int score = 6; score <= 10; score++) {
            scores.add(scoreButton(score, prompt, firstName, secondName, selected, dialog),
                    score - 5, 1);
        }
        for (int score = 11; score <= 15; score++) {
            scores.add(scoreButton(score, prompt, firstName, secondName, selected, dialog),
                    score - 10, 2);
        }
        Button cancel = new Button("Cancel");
        cancel.setMinSize(90, 48);
        cancel.setOnAction(event -> dialog.close());
        Button resetButton = new Button("RESET");
        resetButton.setMinSize(90, 48);
        resetButton.setStyle("-fx-background-color: red; -fx-text-fill: white; -fx-font-weight: bold;");
        resetButton.setOnAction(event -> {
            reset[0] = true;
            dialog.close();
        });
        HBox footer = new HBox(140, cancel, resetButton);
        footer.setPadding(new Insets(14, 0, 0, 0));
        VBox content = new VBox(10, prompt, scores, footer);
        content.setPadding(new Insets(14));
        Scene scene = new Scene(content);
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
            boolean handled = false;
            String character = event.getText();
            if (character != null && character.matches("[0-9]")) {
                if (keyboardScore.length() < 2) {
                    keyboardScore.append(character);
                    prompt.setText("Score for " + (selected[0] < 0 ? firstName : secondName)
                            + ": " + keyboardScore);
                }
                handled = true;
            } else if (event.getCode() == KeyCode.BACK_SPACE) {
                if (!keyboardScore.isEmpty()) keyboardScore.setLength(keyboardScore.length() - 1);
                prompt.setText("Score for " + (selected[0] < 0 ? firstName : secondName)
                        + (keyboardScore.isEmpty() ? "" : ": " + keyboardScore));
                handled = true;
            } else if (event.getCode() == KeyCode.ENTER && !keyboardScore.isEmpty()) {
                int value = Integer.parseInt(keyboardScore.toString());
                if (value < 0 || value > 15) {
                    prompt.setText("Enter a score from 0 to 15");
                    keyboardScore.setLength(0);
                    event.consume();
                    return;
                }
                keyboardSelect(value, prompt, firstName, secondName, selected, dialog);
                keyboardScore.setLength(0);
                handled = true;
            } else if (event.getCode() == KeyCode.ESCAPE) {
                dialog.close();
                handled = true;
            }
            if (handled) event.consume();
        });
        dialog.setScene(scene);
        dialog.setResizable(false);
        dialog.showAndWait();
        if (reset[0]) return Optional.of(new BoutScore(-1, -1, true));
        if (selected[0] < 0 || selected[1] < 0) return Optional.empty();
        return Optional.of(new BoutScore(selected[0], selected[1], false));
    }

    private Button scoreButton(
            int score,
            Label prompt,
            String firstName,
            String secondName,
            int[] selected,
            Stage dialog) {
            Button button = new Button(Integer.toString(score));
            button.setMinSize(70, 62);
            button.setStyle("-fx-font-size: 21px; -fx-background-color: #E0E0E0; "
                    + "-fx-text-fill: black;");
            int value = score;
            button.setOnAction(event -> {
                keyboardSelect(value, prompt, firstName, secondName, selected, dialog);
            });
        return button;
    }

    private void keyboardSelect(
            int value,
            Label prompt,
            String firstName,
            String secondName,
            int[] selected,
            Stage dialog) {
        if (selected[0] < 0) {
            selected[0] = value;
            prompt.setText("Score for " + secondName);
            dialog.setTitle(firstName + "      Vs " + secondName
                    + "   (" + firstName + ": " + value + ")");
        } else {
            selected[1] = value;
            dialog.close();
        }
    }

    private void cycleColors() {
        workbook.current().cycleColor();
        if (workbook.activeRound() == 1) {
            store.cycleRoundOneColor();
        }
        persistAndRefresh();
    }

    private Button headerButton(String text) {
        return headerButton(text, null);
    }

    private Button headerButton(String text, MatrixMetrics metrics) {
        Button button = metrics == null
                ? cellButton(text, "#A0A0A0", "black")
                : cellButton(text, "#A0A0A0", "black", metrics);
        button.setStyle(button.getStyle() + " -fx-font-weight: bold; -fx-font-style: italic;");
        return button;
    }

    private Button cellButton(String text, String background, String foreground) {
        return cellButton(text, background, foreground, matrixMetrics(workbook.current().size()));
    }

    private Button cellButton(
            String text,
            String background,
            String foreground,
            MatrixMetrics metrics) {
        Button button = new Button(text);
        button.setMinSize(metrics.boutWidth(), metrics.cellHeight());
        button.setPrefSize(metrics.boutWidth(), metrics.cellHeight());
        button.setMaxSize(metrics.boutWidth(), metrics.cellHeight());
        button.setStyle("-fx-font-size: " + metrics.fontSize() + "px; -fx-font-weight: bold; "
                + "-fx-background-color: " + background + "; "
                + "-fx-text-fill: " + foreground + "; -fx-background-radius: 0; "
                + "-fx-border-color: black; -fx-border-width: 1; -fx-padding: 1px;");
        return button;
    }

    private MatrixMetrics matrixMetrics(int participantCount) {
        double usableWidth = Math.max(300, root.getWidth() > 0
                ? root.getWidth() - 34 : Screen.getPrimary().getVisualBounds().getWidth() - 48);
        double controlsHeight = 54;
        double tabHeaderHeight = 38;
        double usableHeight = Math.max(160, root.getHeight() > 0
                ? root.getHeight() - controlsHeight - tabHeaderHeight - 24
                : Screen.getPrimary().getVisualBounds().getHeight() - 235);
        double nameWidth = Math.max(140, Math.min(220, usableWidth * 0.15));
        int numericColumns = participantCount + 7;
        double cellWidth = Math.max(30, (usableWidth - nameWidth) / numericColumns);
        double cellHeight = Math.max(28, Math.min(56, usableHeight / (participantCount + 1)));
        double fontSize = Math.max(11, Math.min(18, Math.min(cellWidth * 0.28, cellHeight * 0.36)));
        return new MatrixMetrics(nameWidth, cellWidth, cellHeight, fontSize);
    }

    private record MatrixMetrics(
            double nameWidth,
            double boutWidth,
            double cellHeight,
            double fontSize) {
        MatrixMetrics {
            if (nameWidth < 140) throw new IllegalArgumentException("Name cells are too narrow.");
            if (boutWidth < 30) throw new IllegalArgumentException("Bout cells are too narrow.");
            if (cellHeight < 28) throw new IllegalArgumentException("Cells are too short.");
            if (fontSize < 11) throw new IllegalArgumentException("Cell font is too small.");
        }
    }

    private void refreshStats() {
        Tab selected = roundTabs.getSelectionModel().getSelectedItem();
        if (selected == null || !(selected.getContent() instanceof ScrollPane scroll)
                || !(scroll.getContent() instanceof GridPane grid)) return;
        var ranking = workbook.current().rankingsByParticipant();
        for (int row = 0; row < workbook.current().size(); row++) {
            RoundSession.RankingRow value = ranking.get(row);
            for (int column = 0; column < 6; column++) {
                int targetColumn = workbook.current().size() + 2 + column;
                int targetRow = row + 1;
                Node child = grid.getChildren().stream()
                        .filter(n -> GridPane.getColumnIndex(n) != null
                                && GridPane.getRowIndex(n) != null
                                && GridPane.getColumnIndex(n) == targetColumn
                                && GridPane.getRowIndex(n) == targetRow)
                        .findFirst().orElse(null);
                if (child instanceof Button button) {
                    button.setText(value == null ? ""
                            : switch (column) {
                                case 0 -> Integer.toString(value.victories());
                                case 1 -> Integer.toString(value.given());
                                case 2 -> Integer.toString(value.received());
                                case 3 -> Integer.toString(value.index());
                                case 4 -> value.percent() + "%";
                                default -> Integer.toString(value.position());
                            });
                }

            }
        }
    }

    private Node findNodeAtGridPosition(int gridRow, int gridColumn) {
        Tab selected = roundTabs.getSelectionModel().getSelectedItem();
        if (selected == null || !(selected.getContent() instanceof ScrollPane scroll)
                || !(scroll.getContent() instanceof GridPane grid)) {
            return null;
        }
        return grid.getChildren().stream()
                .filter(node -> GridPane.getRowIndex(node) != null
                        && GridPane.getColumnIndex(node) != null
                        && GridPane.getRowIndex(node) == gridRow
                        && GridPane.getColumnIndex(node) == gridColumn)
                .findFirst().orElse(null);
    }

    private boolean loadCsv() throws IOException {
        FileChooser chooser = csvChooser("Load Round CSV");
        java.io.File selected = chooser.showOpenDialog(owner);
        if (selected == null) return true;
        String csv = Files.readString(selected.toPath());
        String firstLine = csv.lines().findFirst().orElse("");
        if (firstLine.contains("FinalPos")) {
            throw new IllegalArgumentException("Import not done: this data comes from the Merged page.");
        }
        workbook.current().mergeCsv(csv);
        workbook.synchronizeParticipantCount();
        persistAndRefresh();
        showInfo("CSV loaded", "Merged " + workbook.current().activeParticipants().size() + " named participants.");
        return true;
    }

    private boolean saveCsv() throws IOException {
        FileChooser chooser = csvChooser("Save Round CSV");
        chooser.setInitialFileName("BoutRounds_" + workbook.roundLabel() + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HH.mm.ss")) + ".csv");
        java.io.File selected = chooser.showSaveDialog(owner);
        if (selected == null) return true;
        DesktopPaths.rememberDataDirectory(selected.toPath().getParent());
        Files.writeString(selected.toPath(), workbook.current().toCsv());
        showInfo("CSV saved", selected.getName());
        return true;
    }

    private boolean makeQr() throws Exception {
        var image = SwingFXUtils.toFXImage(RoundQrService.generate(workbook.current(), 700), null);
        Alert dialog = new Alert(Alert.AlertType.INFORMATION);
        dialog.initOwner(owner);
        dialog.setTitle("Round QR");
        dialog.setHeaderText("Round " + workbook.activeRound());
        dialog.getDialogPane().setContent(new ImageView(image));
        dialog.showAndWait();
        return true;
    }

    private boolean loadQr() throws Exception {
        ButtonType camera = new ButtonType("Use camera", ButtonBar.ButtonData.OK_DONE);
        ButtonType file = new ButtonType("Load image", ButtonBar.ButtonData.OTHER);
        Alert source = new Alert(Alert.AlertType.CONFIRMATION,
                "Choose a QR input source.", ButtonType.CANCEL, file, camera);
        source.initOwner(owner);
        source.setTitle("Load Round QR");
        source.setHeaderText(null);
        Optional<ButtonType> chosen = source.showAndWait();
        if (chosen.isEmpty() || chosen.get() == ButtonType.CANCEL) return true;
        if (chosen.get() == camera) {
            Optional<String> decoded = CameraQrScanner.scan(owner);
            if (decoded.isEmpty()) {
                showInfo("No QR received",
                        "No camera QR was received. You can still load a QR image file.");
                return true;
            }
            workbook.current().loadQrText(decoded.get());
            workbook.synchronizeParticipantCount();
            persistAndRefresh();
            return true;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Load Round QR image");
        chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
        java.io.File selected = chooser.showOpenDialog(owner);
        if (selected == null) return true;
        workbook.current().loadQrText(RoundQrService.decode(selected.toPath()));
        workbook.synchronizeParticipantCount();
        persistAndRefresh();
        return true;
    }

    private boolean restoreCurrent() throws IOException {
        Path backup = workbook.backupPath(workbook.activeRound());
        if (!Files.isRegularFile(backup)) {
            throw new IllegalArgumentException("No backup exists for round " + workbook.activeRound() + ".");
        }
        workbook.current().loadCsv(Files.readString(backup));
        workbook.synchronizeParticipantCount();
        refresh();
        showInfo("Backup restored", backup.toString());
        return true;
    }

    private boolean reset() throws IOException {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Clear all participant names and bout results in the active round?",
                ButtonType.CANCEL, ButtonType.OK);
        confirmation.initOwner(owner);
        Optional<ButtonType> result = confirmation.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            workbook.current().reset(workbook.current().size());
            workbook.saveCurrentBackup();
            refresh();
        }
        return true;
    }

    private void chooseRoundCount() {
        Alert dialog = new Alert(Alert.AlertType.NONE);
        dialog.initOwner(owner);
        dialog.setTitle("Rounds Nr. in the pool");
        FlowPane grid = new FlowPane(8, 8);
        for (int round = 1; round <= 5; round++) {
            Button button = new Button(Integer.toString(round));
            button.setMinSize(90, 52);
            int selected = round;
            button.setOnAction(event -> {
                dialog.close();
                changeRoundCount(selected);
            });
            grid.getChildren().add(button);
        }
        dialog.getDialogPane().setContent(grid);
        dialog.showAndWait();
    }

    private void showUpcomingBouts() {
        RoundSession session = workbook.current();
        List<Integer> active = session.activeParticipants();
        if (active.size() < 4 || active.size() > 12) {
            showInfo("Next Bouts", "Upcoming bouts are available for 4–12 participants.");
            return;
        }
        String order = findBoutOrder(active.size());
        if (order == null) {
            showError("No bout order is available for this pool size.");
            return;
        }
        String[] names = session.names();
        List<String> next = new ArrayList<>();
        for (String token : order.split("\\s+")) {
            String[] pair = token.split("-");
            if (pair.length != 2) continue;
            int first = active.get(Integer.parseInt(pair[0]) - 1);
            int second = active.get(Integer.parseInt(pair[1]) - 1);
            if (!session.hasBout(first, second)) next.add(names[first] + " - " + names[second]);
            if (next.size() == 6) break;
        }
        showInfo("Next Bouts", next.isEmpty() ? "All bouts have results." : String.join("\n", next));
    }

    private String findBoutOrder(int participants) {
        try (InputStream input = RoundsPage.class.getResourceAsStream("/BoutOrder.txt");
             BufferedReader reader = input == null ? null
                     : new BufferedReader(new InputStreamReader(input))) {
            if (reader == null) return null;
            String line;
            String prefix = "pool of " + participants;
            while ((line = reader.readLine()) != null) {
                if (line.toLowerCase().startsWith(prefix)) return reader.readLine();
            }
            return null;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read BoutOrder.txt", error);
        }
    }

    private void showHelp() {
        String androidHelp;
        try (InputStream input = RoundsPage.class.getResourceAsStream("/help.txt")) {
            androidHelp = input == null
                    ? "Android help text is unavailable."
                    : new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException error) {
            androidHelp = "Android help text could not be loaded: " + error.getMessage();
        }
        TextArea text = new TextArea(androidHelp);
        text.setEditable(false);
        text.setWrapText(true);
        text.setPrefColumnCount(80);
        var bounds = Screen.getPrimary().getVisualBounds();
        text.setMaxHeight(bounds.getHeight() * 0.72);
        text.setPrefHeight(bounds.getHeight() * 0.72);
        ScrollPane scroll = new ScrollPane(text);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        Alert help = new Alert(Alert.AlertType.INFORMATION, "", ButtonType.OK);
        help.initOwner(owner);
        help.setTitle("Help page - Fencing scores V.2.32");
        help.setHeaderText(null);
        help.getDialogPane().setContent(scroll);
        help.getDialogPane().setPrefSize(
                Math.min(760, bounds.getWidth() * 0.8),
                Math.min(bounds.getHeight() * 0.82, 900));
        help.showAndWait();
    }

    private void restoreAtStartup() {
        try {
            int restored = workbook.restoreAvailableBackups();
            if (restored > 0) refreshRoundControls();
        } catch (IOException error) {
            showError("Cannot restore Rounds backup: " + error.getMessage());
        }
        try {
            workbook.markRunning();
        } catch (IOException error) {
            showError("Cannot initialize Rounds backup directory: " + error.getMessage());
        }
    }

    private void persistAndRefresh() {
        persistCurrent();
        refresh();
    }

    private void persistCurrent() {
        try {
            workbook.saveCurrentBackup();
        } catch (IOException error) {
            showError("Cannot save backup: " + error.getMessage());
        }
    }

    private FileChooser csvChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        return chooser;
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(owner);
        alert.setTitle("Cannot complete action");
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
