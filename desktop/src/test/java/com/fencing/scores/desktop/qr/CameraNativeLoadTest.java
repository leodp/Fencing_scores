package com.fencing.scores.desktop.qr;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.bytedeco.javacv.OpenCVFrameGrabber;
import org.junit.jupiter.api.Test;

class CameraNativeLoadTest {
    @Test
    void opencvNativeLibrariesLoad() {
        assertDoesNotThrow(OpenCVFrameGrabber::tryLoad);
    }
}
