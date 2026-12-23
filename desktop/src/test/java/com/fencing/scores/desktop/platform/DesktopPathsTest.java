package com.fencing.scores.desktop.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;

import org.junit.jupiter.api.Test;

class DesktopPathsTest {
    @Test
    void fileDialogsUseAnExistingDefaultOrRememberedDirectory() {
        assertTrue(Files.isDirectory(DesktopPaths.defaultDataDirectory()));
    }

    @Test
    void diagnosticsStayInsideApplicationStateDirectory() {
        assertEquals(DesktopPaths.appStateDirectory(),
                DesktopPaths.diagnosticsFile().getParent());
    }
}
