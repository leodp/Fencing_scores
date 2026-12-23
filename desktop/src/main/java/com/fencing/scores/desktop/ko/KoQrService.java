package com.fencing.scores.desktop.ko;

import com.fencing.scores.desktop.qr.CameraQrScanner;
import com.fencing.scores.desktop.rounds.RoundQrService;
import com.fencing.scores.desktop.platform.DesktopPaths;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.util.Optional;

final class KoQrService {
    private KoQrService() {}

    static void show(Window owner, String csv) {
        try {
            var image = SwingFXUtils.toFXImage(
                    RoundQrService.generatePayload(csv, 700), null);
            Alert dialog = new Alert(Alert.AlertType.INFORMATION, "", ButtonType.OK);
            dialog.initOwner(owner);
            dialog.setTitle("KO QR");
            dialog.setHeaderText(null);
            dialog.getDialogPane().setContent(new ImageView(image));
            dialog.showAndWait();
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    static Optional<String> load(Window owner) {
        Alert source = new Alert(Alert.AlertType.CONFIRMATION,
                "Choose QR source", ButtonType.CANCEL,
                new ButtonType("Load image"),
                new ButtonType("Use camera"));
        source.initOwner(owner);
        ButtonType selected = source.showAndWait().orElse(ButtonType.CANCEL);
        try {
            if (selected.getText().equals("Use camera")) {
                return CameraQrScanner.scan(owner);
            }
            if (selected.getText().equals("Load image")) {
                FileChooser chooser = new FileChooser();
                chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
                chooser.getExtensionFilters().add(
                        new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
                java.io.File image = chooser.showOpenDialog(owner);
                return image == null ? Optional.empty()
                        : Optional.of(RoundQrService.decode(image.toPath()));
            }
            return Optional.empty();
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }
}
