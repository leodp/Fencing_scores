package com.fencing.scores.desktop.ko;

import com.fencing.scores.core.io.KoCsvCodec;
import com.fencing.scores.core.ko.KoMatch;
import com.fencing.scores.core.ko.KoRanking;
import com.fencing.scores.core.ko.MixedKODraw;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.desktop.actions.DesktopActions;
import com.fencing.scores.desktop.platform.DesktopDiagnostics;
import com.fencing.scores.desktop.platform.DesktopPaths;
import com.fencing.scores.desktop.shared.DesktopStore;
import com.fencing.scores.desktop.style.AndroidColors;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.HBox;
import javafx.geometry.Pos;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.animation.PauseTransition;
import javafx.util.Duration;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class KoPage {
    private static final List<String> MODES = List.of(
            "KO",
            "KO with Repechage",
            "Quick KO 1:2 3:4 5:6...",
            "Quick KO 1-4 5-8 9-12...",
            "Quick KO 1-8 9-16 17-24...",
            "Mix-Rounds 1:1 2:2 3:3",
            "Mix-Rounds 1-2:1-2 3-4:3-4",
            "Mix-Rounds 1-4:1-4 5-8:5-8");
    private final Window owner;
    private final DesktopStore store;
    private final ComboBox<String> mode = new ComboBox<>();
    private final BorderPane root = new BorderPane();
    private final ScrollPane treeScroll = new ScrollPane();
    private final List<List<KoMatch>> rounds = new ArrayList<>();
    private final List<GroupBracket> groups = new ArrayList<>();
    private final List<RepechageTree> repechageTrees = new ArrayList<>();
    private final Map<String, Integer> finalPositions = new LinkedHashMap<>();
    private final Map<String, String> positionLabels = new LinkedHashMap<>();
    private final PauseTransition resizeDebounce = new PauseTransition(Duration.millis(80));
    private static final double MATCH_HEIGHT = 34;
    private static final double MATCH_VERTICAL_GAP = 2;

    public KoPage(Window owner, DesktopStore store) {
        this.owner = owner;
        this.store = store;
        mode.getItems().setAll(MODES);
        mode.setValue("KO");
        mode.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                if (!empty && item != null && item.startsWith("Mix-Rounds")) {
                    long distinctGroups = distinctGroups();
                    setDisable(distinctGroups < 2);
                    setTextFill(distinctGroups < 2
                            ? javafx.scene.paint.Color.GRAY
                            : javafx.scene.paint.Color.BLACK);
                }
            }
        });
        mode.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
            }
        });
        HBox controls = new HBox(10, new Label("Mode"), mode);
        controls.setPadding(new Insets(4));
        mode.setOnAction(event -> {
            if (mode.getValue().startsWith("Mix-Rounds") && distinctGroups() < 2) {
                mode.setValue("KO");
                return;
            }
            rebuild();
        });
        root.setTop(controls);
        treeScroll.setPannable(true);
        treeScroll.setFitToHeight(true);
        root.setCenter(treeScroll);
        resizeDebounce.setOnFinished(event -> {
            if (!rounds.isEmpty()) render();
        });
        treeScroll.widthProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue.doubleValue() > 0) resizeDebounce.playFromStart();
        });
        store.mergedRows().addListener(
                (javafx.collections.ListChangeListener<MergedRow>) change -> {
                    if (mode.getValue().startsWith("Mix-Rounds")
                            && distinctGroups() < 2) mode.setValue("KO");
                    mode.setItems(javafx.collections.FXCollections.observableArrayList(MODES));
                    rebuild();
                });
        store.roundOneColorIndexProperty().addListener(
                (observable, oldValue, newValue) -> render());
        rebuild();
    }

    public Node node() {
        return root;
    }

    public boolean handle(DesktopActions.Action action) {
        try {
            return switch (action.id()) {
                case RELOAD -> {
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Reload KO from Merged? Current KO results will be reset.",
                            ButtonType.CANCEL, ButtonType.OK);
                    confirm.initOwner(owner);
                    if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) rebuild();
                    yield true;
                }
                case REPLACE, LOAD_CSV -> load();
                case SAVE_CSV -> save();
                case RESTORE -> restore();
                case MAKE_QR -> {
                    KoQrService.show(owner, exportCsv());
                    yield true;
                }
                case LOAD_QR -> loadQr();
                case HELP -> {
                    info("KO Help", """
                            RELOAD or Replace rebuilds from Merged FinalPos.
                            Click a match, then enter the two scores.
                            Winners propagate to the next column.
                            KO with Repechage also displays loser trees.
                            """);
                    yield true;
                }
                default -> false;
            };
        } catch (Exception error) {
            DesktopDiagnostics.error("KoPage", action.id().name(), error);
            error(error.getMessage());
            return true;
        }
    }

    private void rebuild() {
        rounds.clear();
        groups.clear();
        repechageTrees.clear();
        finalPositions.clear();
        positionLabels.clear();
        List<MergedRow> ordered = new ArrayList<>(store.mergedRows());
        ordered.sort((left, right) -> {
            int l = left.finalPos == null ? Integer.MAX_VALUE : left.finalPos;
            int r = right.finalPos == null ? Integer.MAX_VALUE : right.finalPos;
            return Integer.compare(l, r);
        });
        if (ordered.isEmpty()) {
            treeScroll.setContent(new Label("Load or RELOAD Merged rankings before creating KO."));
            return;
        }
        for (MergedRow row : ordered) finalPositions.put(row.name, row.finalPos);
        int selectedMode = Math.max(0, mode.getItems().indexOf(mode.getValue()));
        if (selectedMode >= 2) {
            buildGroups(ordered, selectedMode);
            autoAdvanceGroups();
            render();
            return;
        }
        List<String> first = new ArrayList<>();
        for (MergedRow row : ordered) {
            first.add(row.name);
            positionLabels.put(row.name, Integer.toString(
                    row.finalPos == null ? row.nr : row.finalPos));
        }
        rounds.addAll(buildBracket(first));
        autoAdvanceByes();
        if ("KO with Repechage".equals(mode.getValue())) {
            buildRepechageTrees("R1", rounds, 0, "");
            refreshRepechageParticipants();
            for (RepechageTree tree : repechageTrees) autoAdvanceBracket(tree.rounds);
        }
        render();
    }

    private void buildGroups(List<MergedRow> ordered, int selectedMode) {
        if (selectedMode <= 4) {
            int groupSize = selectedMode == 2 ? 2 : selectedMode == 3 ? 4 : 8;
            int groupNumber = 1;
            for (int start = 0; start < ordered.size(); start += groupSize) {
                int end = Math.min(start + groupSize, ordered.size());
                List<String> names = ordered.subList(start, end).stream()
                        .map(row -> row.name).toList();
                for (MergedRow row : ordered.subList(start, end)) {
                    positionLabels.put(row.name, Integer.toString(row.finalPos == null
                            ? row.nr : row.finalPos));
                }
                String title = selectedMode == 2
                        ? "Quick " + (start + 1) + ":" + end
                        : "Quick " + (start + 1) + "-" + end;
                groups.add(new GroupBracket("G" + groupNumber++, title,
                        buildBracket(names)));
            }
            return;
        }

        int batchSize = selectedMode == 5 ? 1 : selectedMode == 6 ? 2 : 4;
        Map<Integer, List<MixedKODraw.Participant>> byP = new java.util.TreeMap<>();
        for (MergedRow row : ordered) {
            byP.computeIfAbsent(row.p, ignored -> new ArrayList<>())
                    .add(new MixedKODraw.Participant(
                            row.name, row.group, row.p,
                            row.finalPos == null ? row.nr : row.finalPos));
            positionLabels.put(row.name, row.group + row.p);
        }
        List<Integer> pValues = new ArrayList<>(byP.keySet());
        int groupNumber = 1;
        for (int start = 0; start < pValues.size(); start += batchSize) {
            int end = Math.min(start + batchSize, pValues.size());
            List<MixedKODraw.Participant> participants = new ArrayList<>();
            for (int p = start; p < end; p++) participants.addAll(byP.get(pValues.get(p)));
            int bracketSize = nextPowerOfTwo(Math.max(2, participants.size()));
            List<String> names = MixedKODraw.seed(participants, bracketSize).stream()
                    .map(participant -> participant == null ? "Empty" : participant.name)
                    .toList();
            String title = end - start == 1
                    ? "Mix P=" + pValues.get(start)
                    : "Mix P=" + pValues.get(start) + "-" + pValues.get(end - 1);
            groups.add(new GroupBracket("G" + groupNumber++, title, buildBracket(names)));
        }
    }

    private List<List<KoMatch>> buildBracket(List<String> participants) {
        List<String> names = new ArrayList<>(participants);
        int bracketSize = nextPowerOfTwo(Math.max(2, names.size()));
        while (names.size() < bracketSize) names.add("Empty");
        List<List<KoMatch>> bracket = new ArrayList<>();
        int matchCount = bracketSize / 2;
        int[] seeds = MixedKODraw.bracketSeeding(bracketSize);
        for (int round = 0; matchCount >= 1; round++) {
            List<KoMatch> matches = new ArrayList<>();
            for (int match = 0; match < matchCount; match++) {
                String left = round == 0 ? names.get(seeds[match * 2])
                        : "W" + (match * 2 + 1);
                String right = round == 0 ? names.get(seeds[match * 2 + 1])
                        : "W" + (match * 2 + 2);
                matches.add(new KoMatch(round, match, left, right));
            }
            bracket.add(matches);
            matchCount /= 2;
        }
        return bracket;
    }

    private void autoAdvanceGroups() {
        for (GroupBracket group : groups) {
            autoAdvanceBracket(group.rounds());
        }
    }

    private record GroupBracket(String id, String title, List<List<KoMatch>> rounds) {}

    private int nextPowerOfTwo(int value) {
        int result = 1;
        while (result < value && result < 128) result *= 2;
        return result;
    }

    private void render() {
        if (!groups.isEmpty()) {
            renderGroups();
            return;
        }
        Pane grid = new Pane();
        double matchWidth = Math.max(180, Math.min(280,
                Math.max(600, treeScroll.getWidth() - 30) / Math.max(2, rounds.size()) - 18));
        String[] palette = AndroidColors.RESULT_PAIRS[store.roundOneColorIndex()];
        double ratioDenominator = Math.max(1, rounds.size() - 1);
        List<List<Double>> yPositions = calculateCompactYPositions(rounds);
        List<Double> xPositions = calculateXPositions(matchWidth, rounds.size());
        for (int round = 0; round < rounds.size(); round++) {
            Label heading = new Label(round == rounds.size() - 1 ? "Final" : "Round " + (round + 1));
            heading.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;");
            heading.setLayoutX(xPositions.get(round));
            heading.setLayoutY(0);
            grid.getChildren().add(heading);
            List<KoMatch> matches = rounds.get(round);
            for (int match = 0; match < matches.size(); match++) {
                KoMatch data = matches.get(match);
                int r = round;
                Button button = new Button();
                button.setGraphic(matchGraphic(data));
                button.setMinWidth(matchWidth);
                button.setPrefWidth(matchWidth);
                button.setMinHeight(MATCH_HEIGHT);
                button.setPrefHeight(MATCH_HEIGHT);
                button.setWrapText(false);
                button.setAlignment(javafx.geometry.Pos.CENTER);
                button.setPadding(Insets.EMPTY);
                String background = interpolateHex(
                        palette[0], palette[1], round / ratioDenominator);
                button.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; "
                        + "-fx-background-color: " + background + "; -fx-text-fill: black;"
                        + " -fx-background-radius: 8; -fx-border-radius: 8;");
                button.setOnAction(event -> editMatch(r, data));
                button.setLayoutX(xPositions.get(round));
                button.setLayoutY(30 + yPositions.get(round).get(match));
                grid.getChildren().add(button);
            }
        }
        if ("KO with Repechage".equals(mode.getValue())) {
            addRepechageTrees(grid);
        }
        treeScroll.setFitToWidth(false);
        treeScroll.setFitToHeight(false);
        treeScroll.setContent(grid);
    }

    private void renderGroups() {
        VBox content = new VBox(24);
        content.setPadding(new Insets(10));
        for (GroupBracket group : groups) {
            Label heading = new Label(group.title());
            heading.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
            Pane grid = new Pane();
            renderBracket(grid, group.rounds(), 0, group.title());
            content.getChildren().addAll(heading, grid);
        }
        treeScroll.setFitToWidth(false);
        treeScroll.setFitToHeight(false);
        treeScroll.setContent(content);
    }

    private void addRepechageTrees(Pane grid) {
        List<List<Double>> mainY = calculateCompactYPositions(rounds);
        double mainBottom = mainY.stream()
                .flatMap(List::stream).max(Double::compare).orElse(0.0) + 86;
        Label title = new Label("CONSOLATION BRACKET (Repechage)");
        title.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;");
        title.setLayoutX(0);
        title.setLayoutY(mainBottom);
        grid.getChildren().add(title);
        List<RepechageTree> sorted = new ArrayList<>(repechageTrees);
        sorted.sort((left, right) -> {
            int index = Long.compare(left.weight, right.weight);
            return index != 0 ? index : left.id.compareTo(right.id);
        });
        double treeY = mainBottom + 30;
        double matchWidth = Math.max(180, Math.min(280,
                Math.max(600, treeScroll.getWidth() - 30) / Math.max(2, rounds.size()) - 18));
        List<Double> xPositions = calculateXPositions(matchWidth, rounds.size());
        for (RepechageTree tree : sorted) {
            Label header = new Label(formatTreeHeader(tree.id));
            header.setStyle("-fx-font-size: 12px; -fx-font-style: italic; "
                    + "-fx-text-fill: #D05050;");
            header.setLayoutX(xPositions.get(Math.min(tree.startColumn, xPositions.size() - 1)));
            header.setLayoutY(treeY);
            grid.getChildren().add(header);

            List<List<Double>> positions = calculateRepechageYPositions(tree.rounds);
            double top = treeY + 22;
            for (int round = 0; round < tree.rounds.size(); round++) {
                for (int match = 0; match < tree.rounds.get(round).size(); match++) {
                    KoMatch data = tree.rounds.get(round).get(match);
                    Button button = new Button();
                    button.setGraphic(matchGraphic(data, tree.rounds));
                    button.setMinWidth(matchWidth);
                    button.setPrefWidth(matchWidth);
                    button.setMinHeight(MATCH_HEIGHT);
                    button.setPrefHeight(MATCH_HEIGHT);
                    button.setAlignment(javafx.geometry.Pos.CENTER);
                    button.setAlignment(javafx.geometry.Pos.CENTER);
                    button.setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
                    button.setPadding(Insets.EMPTY);
                    String[] palette = AndroidColors.RESULT_PAIRS[store.roundOneColorIndex()];
                    String background = brighten(interpolateHex(
                            palette[0], palette[1],
                            Math.min(tree.startColumn + round,
                                    Math.max(1, rounds.size() - 1))
                                    / Math.max(1.0, rounds.size() - 1.0)));
                    button.setStyle("-fx-background-color: " + background
                            + "; -fx-background-radius: 8; -fx-border-radius: 8; "
                            + "-fx-border-color: transparent; -fx-font-size: 14px; "
                            + "-fx-font-weight: bold; -fx-padding: 0 8 0 8;");
                    int sourceRound = round;
                    button.setOnAction(event -> editMatch(tree.rounds, sourceRound, data));
                    int displayColumn = Math.min(tree.startColumn + round, xPositions.size() - 1);
                    button.setLayoutX(xPositions.get(displayColumn));
                    button.setLayoutY(top + positions.get(round).get(match));
                    grid.getChildren().add(button);
                }
            }
            double treeBottom = positions.isEmpty() ? top
                    : top + positions.stream().flatMap(List::stream)
                            .max(Double::compare).orElse(0.0) + MATCH_HEIGHT;
            treeY = treeBottom + 28;
        }
    }

    private String brighten(String hex) {
        javafx.scene.paint.Color color = javafx.scene.paint.Color.web(hex);
        return String.format("#%02X%02X%02X",
                Math.round((color.getRed() + 1) / 2 * 255),
                Math.round((color.getGreen() + 1) / 2 * 255),
                Math.round((color.getBlue() + 1) / 2 * 255));
    }

    private void buildRepechageTrees(
            String parentId,
            List<List<KoMatch>> parentRounds,
            int parentStartColumn,
            String parentHistory) {
        for (int sourceRound = 0; sourceRound < parentRounds.size() - 1; sourceRound++) {
            int losers = parentRounds.get(sourceRound).size();
            if (losers < 2) continue;
            String history;
            if (parentHistory.isEmpty()) {
                StringBuilder value = new StringBuilder();
                if (sourceRound == 0) value.append("L");
                else {
                    for (int won = 1; won <= sourceRound; won++) value.append("W").append(won + 1);
                    value.append("L");
                }
                history = value.toString();
            } else {
                StringBuilder value = new StringBuilder(parentHistory);
                int loserColumn = parentStartColumn + sourceRound + 1;
                for (int won = 0; won < sourceRound; won++) {
                    value.append(parentStartColumn + won + 1).append("W");
                }
                value.append(loserColumn).append("L");
                history = value.toString();
            }
            String id = "R1" + history;
            int startColumn = parentStartColumn + sourceRound + 1;
            List<List<KoMatch>> treeRounds = buildRepechageBracket(
                    parentId, sourceRound, id, losers);
            RepechageTree tree = new RepechageTree(
                    id, startColumn, treeRounds, treeWeight(history));
            repechageTrees.add(tree);
            if (treeRounds.size() > 1) {
                buildRepechageTrees(id, treeRounds, startColumn, history);
            }
        }
    }

    private void refreshRepechageParticipants() {
        for (RepechageTree tree : repechageTrees) {
            for (List<KoMatch> round : tree.rounds) {
                for (KoMatch match : round) {
                    match.participant1 = materializeReference(match.participant1);
                    match.participant2 = materializeReference(match.participant2);
                }
            }
        }
    }

    private String materializeReference(String reference) {
        if (reference == null || reference.isBlank()) return "Empty";
        String resolved = resolveReferenceGlobally(reference);
        if (resolved == null || resolved.isBlank()) return "Empty";
        if (isUnresolvedReference(resolved)) return reference;
        return resolved;
    }

    private String resolveReferenceGlobally(String reference) {
        if (!reference.startsWith("L_") && !reference.startsWith("W_")) {
            return resolve(rounds, reference, rounds.size());
        }
        String[] parts = reference.split("_");
        if (parts.length < 4) return reference;
        List<List<KoMatch>> source = findBracket(parts[1], null);
        if (source == null) return reference;
        try {
            int sourceRound = Integer.parseInt(parts[2].substring(1)) - 1;
            int sourceMatch = Integer.parseInt(parts[3]) - 1;
            KoMatch match = source.get(sourceRound).get(sourceMatch);
            String left = resolve(source, match.participant1, sourceRound);
            String right = resolve(source, match.participant2, sourceRound);
            if (reference.startsWith("W_")) {
                return match.winner == null ? reference : match.winner;
            }
            if (match.winner == null) return reference;
            return match.winner.equals(left) ? right : left;
        } catch (Exception ignored) {
            return reference;
        }
    }

    private boolean isUnresolvedReference(String reference) {
        return reference.startsWith("L_") || reference.startsWith("W")
                || reference.startsWith("ML") || reference.startsWith("LW")
                || reference.startsWith("MW") || reference.startsWith("LBW");
    }

    private List<List<KoMatch>> buildRepechageBracket(
            String parentId,
            int sourceRound,
            String treeId,
            int loserCount) {
        List<List<KoMatch>> tree = new ArrayList<>();
        int count = loserCount;
        int round = 0;
        while (count >= 2) {
            List<KoMatch> matches = new ArrayList<>();
            for (int match = 0; match < count / 2; match++) {
                String left = round == 0
                        ? "L_" + parentId + "_R" + (sourceRound + 1) + "_" + (match * 2 + 1)
                        : "W_" + treeId + "_R" + round + "_" + (match * 2 + 1);
                String right = round == 0
                        ? "L_" + parentId + "_R" + (sourceRound + 1) + "_" + (match * 2 + 2)
                        : "W_" + treeId + "_R" + round + "_" + (match * 2 + 2);
                KoMatch value = new KoMatch(round, match, left, right);
                value.treeId = treeId;
                value.displayColumn = round;
                matches.add(value);
            }
            tree.add(matches);
            count /= 2;
            round++;
        }
        return tree;
    }

    private long treeWeight(String history) {
        long weight = 0;
        for (int i = 0; i < history.length(); i++) {
            if (Character.isDigit(history.charAt(i))) {
                int round = Character.getNumericValue(history.charAt(i++));
                while (i < history.length()
                        && Character.isDigit(history.charAt(i))) {
                    round = round * 10 + Character.getNumericValue(history.charAt(i++));
                }
                if (i < history.length() && history.charAt(i) == 'L') {
                    weight += 1L << round;
                }
                i--;
            } else if (history.charAt(i) == 'L') {
                weight += 2;
            }
        }
        return weight;
    }

    private String formatTreeHeader(String id) {
        String body = id.startsWith("R1") ? id.substring(2) : id;
        if (body.isEmpty()) return "Round: 1";
        StringBuilder result = new StringBuilder("Round: 1 ")
                .append(body.charAt(0) == 'L' ? "KO" : "OK");
        int index = 1;
        if (body.charAt(0) == 'W') {
            index = 1;
        }
        while (index < body.length()) {
            int start = index;
            while (index < body.length() && Character.isDigit(body.charAt(index))) index++;
            if (start == index) {
                index++;
                continue;
            }
            int round = Integer.parseInt(body.substring(start, index));
            char marker = index < body.length() ? body.charAt(index++) : 'L';
            result.append(' ').append(round).append(marker == 'W' ? " OK" : " KO");
        }
        return result.toString();
    }

    private List<Double> calculateXPositions(double matchWidth, int roundCount) {
        List<Double> positions = new ArrayList<>();
        if (roundCount == 0) return positions;
        positions.add(0.0);
        for (int round = 1; round < roundCount; round++) {
            double ratio = round == 1 ? 1.0 : 0.35;
            positions.add(positions.get(round - 1) + matchWidth * ratio + 18);
        }
        return positions;
    }

    private long distinctGroups() {
        return store.mergedRows().stream()
                .map(row -> row.group == null ? "A" : row.group)
                .filter(group -> !group.isBlank())
                .distinct()
                .count();
    }

    private record RepechageTree(
            String id,
            int startColumn,
            List<List<KoMatch>> rounds,
            long weight) {}

    private List<List<Double>> calculateCompactYPositions(List<List<KoMatch>> bracket) {
        List<List<Double>> positions = new ArrayList<>();
        double boxHeight = MATCH_HEIGHT;
        double gap = MATCH_VERTICAL_GAP;
        for (int round = 0; round < bracket.size(); round++) {
            List<Double> current = new ArrayList<>();
            for (int match = 0; match < bracket.get(round).size(); match++) {
                if (round == 0) {
                    current.add(match * (boxHeight + gap));
                } else {
                    double first = positions.get(round - 1).get(match * 2);
                    double second = positions.get(round - 1).get(match * 2 + 1);
                    current.add((first + second) / 2);
                }
            }
            positions.add(current);
        }
        return positions;
    }

    private List<List<Double>> calculateRepechageYPositions(List<List<KoMatch>> bracket) {
        List<List<Double>> positions = new ArrayList<>();
        for (int round = 0; round < bracket.size(); round++) {
            List<Double> current = new ArrayList<>();
            for (int match = 0; match < bracket.get(round).size(); match++) {
                if (round == 0) {
                    current.add(match * 2 * (MATCH_HEIGHT + MATCH_VERTICAL_GAP));
                } else {
                    double first = positions.get(round - 1).get(match * 2);
                    double second = positions.get(round - 1).get(match * 2 + 1);
                    current.add((first + second) / 2);
                }
            }
            positions.add(current);
        }
        return positions;
    }

    private void editMatch(int round, KoMatch match) {
        editMatch(rounds, round, match);
    }

    private void editMatch(List<List<KoMatch>> bracket, int round, KoMatch match) {
        String left = resolve(bracket, match.participant1, round);
        String right = resolve(bracket, match.participant2, round);
        if (left == null || right == null) return;
        if ("Empty".equals(left) || "Empty".equals(right)) return;
        Integer first = scorePrompt(left, right);
        if (first == null) return;
        Integer second = scorePrompt(right, left);
        if (second == null) return;
        if (first.equals(second)) {
            clear(match);
        } else {
            match.score1 = first;
            match.score2 = second;
            match.winner = first > second ? left : right;
        }
        clearDependentBracketResults(bracket, round, match);
        autoAdvanceBracket(bracket);
        if (isRepechageMode()) {
            rebuildRepechageState();
        }
        saveBackup();
        render();
        updateFinalRankings();
    }

    private void clearDependentBracketResults(
            List<List<KoMatch>> bracket,
            int changedRound,
            KoMatch changedMatch) {
        if (changedRound + 1 >= bracket.size()) return;
        int sourceMatch = bracket.get(changedRound).indexOf(changedMatch);
        if (sourceMatch < 0) return;
        KoMatch current = changedMatch;
        for (int round = changedRound + 1; round < bracket.size(); round++) {
            int nextIndex = sourceMatch / 2;
            KoMatch next = bracket.get(round).get(nextIndex);
            clear(next);
            if (sourceMatch % 2 == 0) next.participant1 =
                    current.winner == null ? "W" + (sourceMatch + 1) : current.winner;
            else next.participant2 =
                    current.winner == null ? "W" + (sourceMatch + 1) : current.winner;
            current = next;
            sourceMatch = nextIndex;
        }
    }

    private void rebuildRepechageState() {
        Map<String, StoredRepechageResult> saved = saveRepechageResults();
        repechageTrees.clear();
        buildRepechageTrees("R1", rounds, 0, "");
        refreshRepechageParticipants();
        for (RepechageTree tree : repechageTrees) {
            for (int round = 0; round < tree.rounds.size(); round++) {
                for (KoMatch match : tree.rounds.get(round)) {
                    String left = resolve(tree.rounds, match.participant1, round);
                    String right = resolve(tree.rounds, match.participant2, round);
                    StoredRepechageResult old = saved.get(tree.id + ":" + round + ":" + match.matchIndex);
                    if (old == null || !old.left().equals(left) || !old.right().equals(right)) continue;
                    match.score1 = old.score1();
                    match.score2 = old.score2();
                    match.winner = old.winner();
                }
            }
            autoAdvanceBracket(tree.rounds);
        }
    }

    private Map<String, StoredRepechageResult> saveRepechageResults() {
        Map<String, StoredRepechageResult> saved = new LinkedHashMap<>();
        for (RepechageTree tree : repechageTrees) {
            for (int round = 0; round < tree.rounds.size(); round++) {
                for (KoMatch match : tree.rounds.get(round)) {
                    if (match.score1 < 0 || match.score2 < 0) continue;
                    String left = resolve(tree.rounds, match.participant1, round);
                    String right = resolve(tree.rounds, match.participant2, round);
                    if (isUnresolvedReference(left) || isUnresolvedReference(right)) continue;
                    saved.put(tree.id + ":" + round + ":" + match.matchIndex,
                            new StoredRepechageResult(
                                    left, right, match.score1, match.score2, match.winner));
                }
            }
        }
        return saved;
    }

    private record StoredRepechageResult(
            String left,
            String right,
            int score1,
            int score2,
            String winner) {}

    private void renderBracket(
            Pane grid,
            List<List<KoMatch>> bracket,
            int columnOffset,
            String title) {
        double matchWidth = Math.max(180, Math.min(280,
                Math.max(600, treeScroll.getWidth() - 30)
                        / Math.max(2, bracket.size()) - 18));
        List<List<Double>> positions = calculateCompactYPositions(bracket);
        List<Double> xPositions = calculateXPositions(matchWidth, bracket.size());
        for (int round = 0; round < bracket.size(); round++) {
            for (int match = 0; match < bracket.get(round).size(); match++) {
                KoMatch data = bracket.get(round).get(match);
                int currentRound = round;
                Button button = new Button();
                button.setGraphic(matchGraphic(data, bracket));
                button.setMinWidth(matchWidth);
                button.setMinHeight(MATCH_HEIGHT);
                button.setPrefHeight(MATCH_HEIGHT);
                button.setAlignment(javafx.geometry.Pos.CENTER);
                button.setPadding(Insets.EMPTY);
                String[] palette = AndroidColors.RESULT_PAIRS[store.roundOneColorIndex()];
                String background = interpolateHex(
                        palette[0], palette[1],
                        round / Math.max(1.0, bracket.size() - 1.0));
                button.setStyle("-fx-background-color: " + background + "; "
                        + "-fx-background-radius: 8; -fx-border-radius: 8;");
                button.setOnAction(event -> editMatch(
                        bracket, currentRound, data));
                int displayRound = Math.min(columnOffset + round, xPositions.size() - 1);
                button.setLayoutX(xPositions.get(displayRound));
                button.setLayoutY(positions.get(round).get(match));
                grid.getChildren().add(button);
            }
        }
        double maxY = positions.stream().flatMap(List::stream)
                .max(Double::compare).orElse(0.0);
        grid.setPrefHeight(maxY + MATCH_HEIGHT + 8);
        grid.setMinHeight(maxY + MATCH_HEIGHT + 8);
        grid.setPrefWidth(bracket.size() * (matchWidth + 18));
    }

    private Integer scorePrompt(String first, String second) {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(owner);
        dialog.setTitle(first + " vs " + second);
        GridPane scores = new GridPane();
        scores.setHgap(4);
        scores.setVgap(4);
        final Integer[] value = {null};
        for (int score = 0; score <= 15; score++) {
            Button button = new Button(Integer.toString(score));
            button.setMinSize(64, 50);
            int selected = score;
            button.setOnAction(event -> {
                value[0] = selected;
                dialog.close();
            });
            scores.add(button, score % 6, score / 6);
        }
        Button reset = new Button("RESET");
        reset.setOnAction(event -> {
            value[0] = -1;
            dialog.close();
        });
        scores.add(reset, 5, 3);
        dialog.getDialogPane().setContent(scores);
        dialog.showAndWait();
        return value[0];
    }

    private void clear(KoMatch match) {
        match.score1 = -1;
        match.score2 = -1;
        match.winner = null;
    }

    private void propagate(int startingRound) {
        propagate(rounds, startingRound);
    }

    private void propagate(List<List<KoMatch>> bracket, int startingRound) {
        for (int round = startingRound; round < bracket.size() - 1; round++) {
            for (int match = 0; match < bracket.get(round).size(); match++) {
                KoMatch completed = bracket.get(round).get(match);
                if (completed.winner == null) continue;
                KoMatch next = bracket.get(round + 1).get(match / 2);
                if (match % 2 == 0) next.participant1 = completed.winner;
                else next.participant2 = completed.winner;
            }
        }
    }

    private void autoAdvanceByes() {
        if (rounds.isEmpty()) return;
        autoAdvanceBracket(rounds);
    }

    private void autoAdvanceBracket(List<List<KoMatch>> bracket) {
        for (int round = 0; round < bracket.size(); round++) {
            for (KoMatch match : bracket.get(round)) {
                String left = resolve(bracket, match.participant1, round);
                String right = resolve(bracket, match.participant2, round);
                if (isUnresolvedReference(left) || isUnresolvedReference(right)) continue;
                if (match.winner != null) continue;
                if ("Empty".equals(left) && !"Empty".equals(right)) {
                    match.winner = right;
                    match.score1 = 0;
                    match.score2 = 15;
                } else if (!"Empty".equals(left) && "Empty".equals(right)) {
                    match.winner = left;
                    match.score1 = 15;
                    match.score2 = 0;
                } else if ("Empty".equals(left) && "Empty".equals(right)) {
                    match.winner = left;
                    match.score1 = 15;
                    match.score2 = 0;
                }
            }
            propagate(bracket, round);
        }
    }

    private boolean isRepechageMode() {
        return "KO with Repechage".equals(mode.getValue());
    }

    private javafx.scene.Node matchGraphic(KoMatch match) {
        return matchGraphic(match, rounds);
    }

    private javafx.scene.Node matchGraphic(KoMatch match, List<List<KoMatch>> bracket) {
        String left = resolve(bracket, match.participant1, match.roundIndex);
        String right = resolve(bracket, match.participant2, match.roundIndex);
        String leftRank = participantLabel(left);
        String rightRank = participantLabel(right);
        boolean hasResult = match.hasResult();
        boolean leftWinner = !hasResult
                ? false
                : match.winner != null && match.winner.equals(left);
        boolean rightWinner = !hasResult
                ? false
                : match.winner != null && match.winner.equals(right);
        Text leftText = resultText(leftRank, leftWinner);
        Text middle = new Text(" " + (hasResult
                ? match.score1 + ":" + match.score2 : "Vs") + " ");
        middle.setFill(javafx.scene.paint.Color.web("#222222"));
        middle.setStyle("-fx-font-weight: bold;");
        Text rightText = resultText(rightRank, rightWinner);
        if (!hasResult) {
            leftText.setFill(javafx.scene.paint.Color.BLACK);
            rightText.setFill(javafx.scene.paint.Color.BLACK);
        }
        TextFlow flow = new TextFlow(leftText, middle, rightText);
        flow.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        flow.setLineSpacing(0);
        flow.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox centered = new HBox(flow);
        centered.setAlignment(Pos.CENTER);
        centered.setMinHeight(MATCH_HEIGHT);
        centered.setPrefHeight(MATCH_HEIGHT);
        centered.setMaxHeight(MATCH_HEIGHT);
        centered.setFillHeight(false);
        centered.setPadding(Insets.EMPTY);
        return centered;
    }

    private Text resultText(String value, boolean winner) {
        Text text = new Text(value);
        text.setFill(winner
                ? javafx.scene.paint.Color.web("#1976D2")
                : javafx.scene.paint.Color.web("#D32F2F"));
        text.setStyle("-fx-font-weight: bold;");
        return text;
    }

    private String interpolateHex(String from, String to, double ratio) {
        javafx.scene.paint.Color start = javafx.scene.paint.Color.web(from);
        javafx.scene.paint.Color end = javafx.scene.paint.Color.web(to);
        return String.format("#%02X%02X%02X",
                Math.round((start.getRed() * (1 - ratio) + end.getRed() * ratio) * 255),
                Math.round((start.getGreen() * (1 - ratio) + end.getGreen() * ratio) * 255),
                Math.round((start.getBlue() * (1 - ratio) + end.getBlue() * ratio) * 255));
    }

    private String participantLabel(String name) {
        if (name == null) return "";
        if (positionLabels.containsKey(name)) {
            return positionLabels.get(name) + " " + name;
        }
        Integer position = finalPositions.get(name);
        return position == null ? name : "(" + position + ") " + name;
    }

    private String resolve(String reference, int round) {
        return resolve(rounds, reference, round);
    }

    private String resolve(List<List<KoMatch>> bracket, String reference, int round) {
        if (reference == null) return "";
        if (reference.startsWith("L_") || reference.startsWith("W_")) {
            String[] parts = reference.split("_");
            if (parts.length != 4) return reference;
            List<List<KoMatch>> source = findBracket(parts[1], bracket);
            if (source == null) return reference;
            try {
                int sourceRound = Integer.parseInt(parts[2].substring(1)) - 1;
                int sourceMatch = Integer.parseInt(parts[3]) - 1;
                if (sourceRound < 0 || sourceRound >= source.size()
                        || sourceMatch < 0 || sourceMatch >= source.get(sourceRound).size()) {
                    return reference;
                }
                KoMatch match = source.get(sourceRound).get(sourceMatch);
                String left = resolve(source, match.participant1, sourceRound);
                String right = resolve(source, match.participant2, sourceRound);
                if (reference.startsWith("W_")) {
                    return match.winner == null ? reference : resolve(source, match.winner, sourceRound);
                }
                if (match.winner == null) return reference;
                return match.winner.equals(left) ? right : left;
            } catch (Exception ignored) {
                return reference;
            }
        }
        if (!reference.startsWith("W") || round == 0) return reference;
        try {
            int match = Integer.parseInt(reference.substring(1)) - 1;
            KoMatch source = bracket.get(round - 1).get(match);
            return source.winner == null ? reference : source.winner;
        } catch (Exception ignored) {
            return reference;
        }
    }

    private List<List<KoMatch>> findBracket(
            String treeId,
            List<List<KoMatch>> fallback) {
        if ("R1".equals(treeId)) return rounds;
        for (RepechageTree tree : repechageTrees) {
            if (tree.id.equals(treeId)) return tree.rounds;
        }
        return fallback;
    }

    private String matchLoser(KoMatch match) {
        String left = resolve(match.participant1, match.roundIndex);
        String right = resolve(match.participant2, match.roundIndex);
        if (match.winner == null) return null;
        return match.winner.equals(left) ? right : left;
    }

    private void updateFinalRankings() {
        List<String> names = new ArrayList<>(finalPositions.keySet());
        store.setFinalRankings(KoRanking.rankStandard(
                names, rounds, finalPositions, null, null,
                reference -> reference));
    }

    private boolean save() {
        FileChooser chooser = csvChooser("Save KO CSV");
        chooser.setInitialFileName("KO_results.csv");
        java.io.File selected = chooser.showSaveDialog(owner);
        if (selected == null) return true;
        DesktopPaths.rememberDataDirectory(selected.toPath().getParent());
        try {
            Files.writeString(selected.toPath(), exportCsv());
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
        return true;
    }

    private boolean load() {
        FileChooser chooser = csvChooser("Load KO CSV");
        java.io.File selected = chooser.showOpenDialog(owner);
        if (selected == null) return true;
        loadCsv(read(selected.toPath()));
        render();
        updateFinalRankings();
        return true;
    }

    private boolean restore() {
        if (!Files.isRegularFile(store.koBackup())) return true;
        loadCsv(read(store.koBackup()));
        render();
        return true;
    }

    private boolean loadQr() {
        KoQrService.load(owner).ifPresent(csv -> {
            loadCsv(csv);
            render();
            updateFinalRankings();
        });
        return true;
    }

    private void loadCsv(String csv) {
        List<KoCsvCodec.MatchRow> rows = KoCsvCodec.parseMatchRows(csv.lines().toList());
        Map<String, KoMatch> index = new HashMap<>();
        for (List<KoMatch> round : rounds) {
            for (KoMatch match : round) index.put(match.treeId
                    + ":" + match.roundIndex + ":" + match.matchIndex, match);
        }
        for (KoCsvCodec.MatchRow row : rows) {
            KoMatch match = index.get(row.treeId + ":" + (row.roundIndex - 1)
                    + ":" + (row.matchIndex - 1));
            if (match == null) continue;
            match.participant1 = row.participant1;
            match.participant2 = row.participant2;
            match.score1 = row.score1 == null ? -1 : row.score1;
            match.score2 = row.score2 == null ? -1 : row.score2;
            match.winner = row.winner;
        }
    }

    private String exportCsv() {
        StringBuilder csv = new StringBuilder(KoCsvCodec.HEADER).append('\n');
        for (List<KoMatch> round : rounds) {
            for (KoMatch match : round) {
                csv.append(KoCsvCodec.encodeMatchRow(new KoCsvCodec.MatchRow(
                        match.treeId, match.roundIndex + 1, match.matchIndex + 1,
                        match.participant1, match.score1 < 0 ? null : match.score1,
                        match.participant2, match.score2 < 0 ? null : match.score2,
                        match.winner))).append('\n');
            }
        }
        return csv.toString();
    }

    private void saveBackup() {
        try {
            Files.createDirectories(store.koBackup().getParent());
            Files.writeString(store.koBackup(), exportCsv());
        } catch (Exception error) {
            DesktopDiagnostics.error("KoPage", "Cannot save backup", error);
        }
    }

    private String read(java.nio.file.Path path) {
        try {
            return Files.readString(path);
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    private FileChooser csvChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        return chooser;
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
