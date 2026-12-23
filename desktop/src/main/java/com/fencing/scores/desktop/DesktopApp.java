package com.fencing.scores.desktop;

import com.fencing.scores.desktop.actions.ActionDispatcher;
import com.fencing.scores.desktop.actions.DesktopActions;
import com.fencing.scores.desktop.platform.JavaFxWindowAreaProvider;
import com.fencing.scores.desktop.platform.WindowArea;
import com.fencing.scores.desktop.platform.WindowAreaProvider;
import com.fencing.scores.desktop.rounds.RoundsPage;
import com.fencing.scores.desktop.merged.MergedPage;
import com.fencing.scores.desktop.ko.KoPage;
import com.fencing.scores.desktop.finals.FinalPage;
import com.fencing.scores.desktop.shared.DesktopStore;
import com.fencing.scores.desktop.platform.DesktopDiagnostics;
import com.fencing.scores.desktop.style.AndroidColors;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

public final class DesktopApp extends Application implements ActionDispatcher {
    private static final String APP_NAME = "Fence!";
    private static final String VERSION = "2.32";

    private final WindowAreaProvider windowAreaProvider = new JavaFxWindowAreaProvider();
    private TabPane pages;
    private Label status;
    private RoundsPage roundsPage;
    private MergedPage mergedPage;
    private KoPage koPage;
    private FinalPage finalPage;

    @Override
    public void start(Stage stage) {
        DesktopStore store = new DesktopStore();
        roundsPage = new RoundsPage(stage, store);
        roundsPage.setQuitAction(javafx.application.Platform::exit);
        mergedPage = new MergedPage(stage, store, roundsPage.workbook()::aggregateMergedRows);
        koPage = new KoPage(stage, store);
        finalPage = new FinalPage(stage, store);
        pages = createPages(roundsPage.node(), mergedPage.node(), koPage.node(), finalPage.node());
        status = new Label("Ready");
        status.setPadding(new Insets(8, 12, 8, 12));

        BorderPane root = new BorderPane();
        root.setTop(createTitle());
        root.setCenter(pages);
        root.setBottom(status);

        WindowArea area = windowAreaProvider.primaryUsableArea();
        Scene scene = new Scene(root, area.width(), area.height());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);

        stage.setTitle(APP_NAME + " " + VERSION);
        stage.setX(area.x());
        stage.setY(area.y());
        stage.setWidth(area.width());
        stage.setHeight(area.height());
        stage.setMinWidth(Math.min(960, area.width()));
        stage.setMinHeight(Math.min(640, area.height()));
        stage.setScene(scene);
        stage.show();
    }

    private Label createTitle() {
        Label title = new Label(APP_NAME + " " + VERSION);
        title.setMaxWidth(Double.MAX_VALUE);
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-padding: 12px;");
        return title;
    }

    private TabPane createPages(Node roundsNode, Node mergedNode, Node koNode, Node finalNode) {
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getTabs().addAll(
                createPage(DesktopActions.Page.ROUNDS, "Rounds", roundsNode),
                createPage(DesktopActions.Page.MERGED, "Merged", mergedNode),
                createPage(DesktopActions.Page.KO, "KO", koNode),
                createPage(DesktopActions.Page.FINAL, "Final", finalNode));
        return tabPane;
    }

    private Tab createPage(DesktopActions.Page pageId, String title, Node content) {
        BorderPane page = new BorderPane();
        page.setCenter(content);
        page.setBottom(createPageActions(pageId));
        return new Tab(title, page);
    }

    private Tab createPlaceholderPage(DesktopActions.Page pageId, String title, String content) {
        BorderPane page = new BorderPane();
        Label placeholder = new Label(content);
        placeholder.setStyle("-fx-font-size: 18px;");
        placeholder.setWrapText(true);
        placeholder.setMaxWidth(800);
        page.setCenter(placeholder);
        page.setBottom(createPageActions(pageId));
        return new Tab(title, page);
    }

    private Region createPageActions(DesktopActions.Page page) {
        FlowPane actions = new FlowPane();
        actions.setHgap(8);
        actions.setVgap(8);
        actions.setPadding(new Insets(12));
        for (DesktopActions.Action action : DesktopActions.forPage(page)) {
            if (action.id() == DesktopActions.Id.SWEEP_PREVIOUS_PAGE
                    || action.id() == DesktopActions.Id.SWEEP_NEXT_PAGE
                    || action.id() == DesktopActions.Id.MOVE_SELECTION_UP
                    || action.id() == DesktopActions.Id.MOVE_SELECTION_DOWN
                    || action.id() == DesktopActions.Id.CONFIRM
                    || action.id() == DesktopActions.Id.CANCEL) {
                continue;
            }
            Button button = new Button(action.label());
            button.setMinWidth(110);
            styleActionButton(button, action.id());
            button.setOnAction(event -> dispatch(action));
            actions.getChildren().add(button);
        }
        return actions;
    }

    private void styleActionButton(Button button, DesktopActions.Id id) {
        String background = switch (id) {
            case SAVE_CSV, MAKE_QR -> AndroidColors.SAVE_YELLOW;
            case QUIT -> AndroidColors.QUIT_RED;
            case RELOAD -> "#388E3C";
            case HELP -> "#388E3C";
            default -> AndroidColors.ACTION_BLUE;
        };
        boolean darkText = id == DesktopActions.Id.SAVE_CSV
                || id == DesktopActions.Id.MAKE_QR;
        button.setTextFill(darkText ? Color.BLACK : Color.WHITE);
        button.setBackground(new Background(new BackgroundFill(
                Color.web(javafxColor(background)),
                new CornerRadii(8), Insets.EMPTY)));
        button.setStyle("-fx-font-weight: bold;");
    }

    private String javafxColor(String androidColor) {
        if (androidColor != null && androidColor.startsWith("#")
                && androidColor.length() == 9) {
            return "#" + androidColor.substring(3);
        }
        return androidColor;
    }

    private void handleKeyPressed(KeyEvent event) {
        if (event.getTarget() instanceof TextInputControl) return;
        DesktopActions.findByKey(
                        event.getCode().name(),
                        event.isControlDown(),
                        event.isAltDown(),
                        event.isShiftDown())
                .ifPresent(action -> {
                    event.consume();
                    dispatch(action);
                });
    }

    @Override
    public void dispatch(DesktopActions.Action action) {
        status.setText(action.description());
        int page = pages.getSelectionModel().getSelectedIndex();
        if (page == 0 && roundsPage.handle(action)) return;
        if (page == 1 && mergedPage.handle(action)) return;
        if (page == 2 && koPage.handle(action)) return;
        if (page == 3 && finalPage.handle(action)) return;
        switch (action.id()) {
            case SWEEP_PREVIOUS_PAGE -> pages.getSelectionModel().selectPrevious();
            case SWEEP_NEXT_PAGE -> pages.getSelectionModel().selectNext();
            case QUIT -> javafx.application.Platform.exit();
            default -> { }
        }
    }

    @Override
    public void stop() throws Exception {
        DesktopDiagnostics.info("DesktopApp", "Application stopping");
        if (roundsPage != null) roundsPage.cleanShutdown();
        super.stop();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
