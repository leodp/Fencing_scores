package com.fencing.scores.desktop.qr;

import com.fencing.scores.desktop.rounds.RoundQrService;
import com.fencing.scores.desktop.platform.DesktopDiagnostics;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.OpenCVFrameGrabber;
import static org.bytedeco.opencv.global.opencv_videoio.CAP_DSHOW;
import static org.bytedeco.opencv.global.opencv_videoio.CAP_MSMF;
import static org.bytedeco.opencv.global.opencv_videoio.CAP_V4L2;

import java.awt.image.BufferedImage;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Locale;
import javafx.util.Duration;
import java.lang.reflect.Field;

public final class CameraQrScanner {
    private static final int FRAME_DELAY_MS = 100;
    private static final int[][] CAPTURE_MODES = {
        {1920, 1080},
        {1280, 720},
        {1024, 576},
        {800, 600},
        {640, 480}
    };

    private CameraQrScanner() {}

    public static Optional<String> scan(Window owner) {
        DesktopDiagnostics.info("CameraQrScanner", "Scan requested on "
                + System.getProperty("os.name"));
        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("Scan Round QR");

        ImageView preview = new ImageView();
        preview.setPreserveRatio(true);
        preview.setFitWidth(760);
        preview.setFitHeight(500);
        Label message = new Label("Opening camera...");
        Button cancel = new Button("Cancel");

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));
        root.setCenter(preview);
        HBox footer = new HBox(12, message, cancel);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(8, 0, 0, 0));
        root.setBottom(footer);
        dialog.setScene(new Scene(root));

        AtomicBoolean running = new AtomicBoolean(true);
        AtomicBoolean started = new AtomicBoolean(false);
        AtomicReference<String> result = new AtomicReference<>();
        ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "fencing-camera-qr");
            thread.setDaemon(true);
            return thread;
        });

        cancel.setOnAction(event -> dialog.close());
        dialog.setOnCloseRequest(event -> running.set(false));
        PauseTransition openingWatchdog = new PauseTransition(Duration.seconds(10));
        openingWatchdog.setOnFinished(event -> {
            if (running.get() && result.get() == null) {
                message.setText(cameraHelp("camera device did not respond within 10 seconds"));
                cancel.setText("Close");
            }
        });
        dialog.setOnShown(event -> openingWatchdog.playFromStart());

        worker.submit(() -> {
            Java2DFrameConverter converter = new Java2DFrameConverter();
            String lastError = null;
            String[] descriptions;
            try {
                descriptions = OpenCVFrameGrabber.getDeviceDescriptions();
            } catch (Exception error) {
                descriptions = new String[0];
                lastError = error.getMessage() == null
                        ? error.getClass().getSimpleName() : error.getMessage();
                DesktopDiagnostics.error("CameraQrScanner",
                        "Device enumeration failed", error);
            }
            int cameraCount = Math.max(1, Math.min(6, descriptions.length));
            int[] backendPreferences = windowsCameraBackends();
            for (int attempt = 0; attempt < cameraCount * backendPreferences.length && running.get(); attempt++) {
                int cameraIndex = attempt / backendPreferences.length;
                int backend = backendPreferences[attempt % backendPreferences.length];
                int currentCameraIndex = cameraIndex;
                String backendName = backendName(backend);
                String currentDescription = currentCameraIndex < descriptions.length
                        ? descriptions[currentCameraIndex] : "camera " + currentCameraIndex;
                OpenCVFrameGrabber grabber = null;
                try {
                    int[] selectedMode = null;
                    for (int[] mode : CAPTURE_MODES) {
                        OpenCVFrameGrabber candidate = createGrabber(cameraIndex, backend);
                        candidate.setImageWidth(mode[0]);
                        candidate.setImageHeight(mode[1]);
                        candidate.setTimeout(4000);
                        Platform.runLater(() -> message.setText(
                                "Probing " + currentDescription + " at "
                                        + mode[0] + "x" + mode[1] + " via "
                                        + backendName + "..."));
                        try {
                            candidate.start();
                            grabber = candidate;
                            selectedMode = mode;
                            break;
                        } catch (Exception modeError) {
                            DesktopDiagnostics.info("CameraQrScanner",
                                    "Mode " + mode[0] + "x" + mode[1]
                                            + " rejected on " + backendName + ": "
                                            + modeError.getMessage());
                            try {
                                candidate.stop();
                            } catch (Exception ignored) {
                            }
                        }
                    }
                    if (grabber == null) {
                        throw new IllegalStateException(
                                "camera rejected all supported capture modes");
                    }
                    int[] activeMode = selectedMode;
                    DesktopDiagnostics.info("CameraQrScanner", "Using "
                            + activeMode[0] + "x" + activeMode[1] + " on "
                            + currentDescription + " with " + backendName);
                    started.set(true);
                    Platform.runLater(() -> message.setText("Camera " + currentCameraIndex
                            + " (" + currentDescription + ", " + backendName
                            + ") - align the QR inside the image"));
                    int emptyFrames = 0;
                    while (running.get()) {
                        Frame frame = grabber.grab();
                        BufferedImage image = frame == null ? null : converter.convert(frame);
                        if (image == null) {
                            if (++emptyFrames > 25) {
                                throw new IllegalStateException(
                                        "camera " + cameraIndex + " opened but produced no frames; "
                                                + "check OS privacy permission and close other camera apps");
                            }
                            Thread.sleep(FRAME_DELAY_MS);
                            continue;
                        }
                        emptyFrames = 0;
                        Platform.runLater(() -> preview.setImage(SwingFXUtils.toFXImage(image, null)));
                        String decoded = RoundQrService.tryDecode(image);
                        if (decoded != null) {
                            result.compareAndSet(null, decoded);
                            running.set(false);
                            Platform.runLater(dialog::close);
                            return;
                        }
                        Thread.sleep(FRAME_DELAY_MS);
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception error) {
                    lastError = error.getMessage() == null
                            ? error.getClass().getSimpleName() : error.getMessage();
                    DesktopDiagnostics.error("CameraQrScanner",
                            "Camera " + currentCameraIndex + " failed on "
                                    + backendName, error);
                    started.set(false);
                } finally {
                    if (grabber != null) {
                        try {
                            grabber.stop();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            String error = lastError;
            DesktopDiagnostics.info("CameraQrScanner",
                    "Scan stopped; result=" + (result.get() == null ? "none" : "decoded")
                            + "; lastError=" + error);
            Platform.runLater(() -> {
                message.setText(cameraHelp(error));
                cancel.setText("Close");
            });
        });

        dialog.showAndWait();
        openingWatchdog.stop();
        running.set(false);
        worker.shutdownNow();
        if (!started.get() && result.get() == null) return Optional.empty();
        return Optional.ofNullable(result.get());
    }

    private static String cameraHelp(String error) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String guidance;
        if (os.contains("win")) {
            guidance = "On Windows enable Settings > Privacy & security > Camera, "
                    + "including camera access for desktop apps.";
        } else if (os.contains("linux")) {
            guidance = "On Linux verify /dev/video* exists and that your user belongs "
                    + "to the camera/video group.";
        } else {
            guidance = "Check the operating-system camera permission.";
        }
        String detail = error == null || error.isBlank() ? "" : " Device error: " + error;
        return "No usable camera was found. " + guidance + detail
                + " Load a QR image file as fallback.";
    }

    private static int[] windowsCameraBackends() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return new int[] {CAP_DSHOW, CAP_MSMF};
        return new int[] {CAP_V4L2};
    }

    private static String backendName(int backend) {
        if (backend == CAP_DSHOW) return "DirectShow";
        if (backend == CAP_MSMF) return "Media Foundation";
        if (backend == CAP_V4L2) return "V4L2";
        return "auto";
    }

    private static OpenCVFrameGrabber createGrabber(int cameraIndex, int backend) {
        OpenCVFrameGrabber grabber = new OpenCVFrameGrabber(cameraIndex);
        try {
            Field field = OpenCVFrameGrabber.class.getDeclaredField("apiPreference");
            field.setAccessible(true);
            field.setInt(grabber, backend);
        } catch (ReflectiveOperationException error) {
            DesktopDiagnostics.error("CameraQrScanner",
                    "Cannot select OpenCV backend " + backend, error);
        }
        return grabber;
    }
}
