package com.fencing.scores.desktop.platform;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class DesktopDiagnostics {
    private DesktopDiagnostics() {}

    public static void info(String component, String message) {
        write("INFO", component, message, null);
    }

    public static void error(String component, String message, Throwable error) {
        write("ERROR", component, message, error);
    }

    private static synchronized void write(
            String level,
            String component,
            String message,
            Throwable error) {
        try {
            Files.createDirectories(DesktopPaths.appStateDirectory());
            StringBuilder line = new StringBuilder(Instant.now().toString())
                    .append(' ').append(level)
                    .append(" [").append(component).append("] ")
                    .append(message);
            if (error != null) {
                StringWriter stack = new StringWriter();
                error.printStackTrace(new PrintWriter(stack));
                line.append(System.lineSeparator()).append(stack);
            }
            line.append(System.lineSeparator());
            Files.writeString(
                    DesktopPaths.diagnosticsFile(),
                    line,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
