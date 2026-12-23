package com.fencing.scores.desktop.merged;

import com.fencing.scores.core.io.MergedCsvCodec;
import com.fencing.scores.core.io.QrPayloadCodec;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.desktop.qr.CameraQrScanner;
import com.fencing.scores.desktop.rounds.RoundQrService;
import com.fencing.scores.desktop.platform.DesktopPaths;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

final class MergedQrService {
    private MergedQrService() {}

    static void show(Window owner, List<MergedRow> rows) {
        try {
            var image = SwingFXUtils.toFXImage(
                    RoundQrService.generatePayload(MergedCsvCodec.encode(rows), 700), null);
            Alert dialog = new Alert(Alert.AlertType.INFORMATION, "", ButtonType.OK);
            dialog.initOwner(owner);
            dialog.setTitle("Merged QR");
            dialog.setHeaderText(null);
            dialog.getDialogPane().setContent(new ImageView(image));
            dialog.showAndWait();
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    static List<MergedRow> load(Window owner) {
        Alert source = new Alert(Alert.AlertType.CONFIRMATION,
                "Choose QR source", ButtonType.CANCEL,
                new ButtonType("Load image"),
                new ButtonType("Use camera"));
        source.initOwner(owner);
        ButtonType selected = source.showAndWait().orElse(ButtonType.CANCEL);
        try {
            String decoded;
            if (selected.getText().equals("Use camera")) {
                Optional<String> camera = CameraQrScanner.scan(owner);
                if (camera.isEmpty()) return null;
                decoded = camera.get();
            } else if (selected.getText().equals("Load image")) {
                FileChooser chooser = new FileChooser();
                chooser.setInitialDirectory(DesktopPaths.defaultDataDirectory().toFile());
                chooser.getExtensionFilters().add(
                        new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
                java.io.File image = chooser.showOpenDialog(owner);
                if (image == null) return null;
                decoded = RoundQrService.decode(image.toPath());
            } else {
                return null;
            }
            List<MergedRow> rows = MergedCsvCodec.parse(decoded);
            if (rows.isEmpty()) throw new IllegalArgumentException("QR does not contain Merged data.");
            return rows;
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }
}
