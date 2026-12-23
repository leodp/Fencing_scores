package com.fencing.scores.desktop.style;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AndroidColorsTest {
    @Test
    void actionColorsMatchAndroidResources() {
        assertEquals("#1976D2", AndroidColors.ACTION_BLUE);
        assertEquals("#FFD800", AndroidColors.SAVE_YELLOW);
        assertEquals("#D32F2F", AndroidColors.QUIT_RED);
    }

    @Test
    void resultPaletteMatchesAndroidRoundFragment() {
        assertEquals(6, AndroidColors.RESULT_PAIRS.length);
        assertEquals("#FFD700", AndroidColors.RESULT_PAIRS[0][0]);
        assertEquals("#FF7F50", AndroidColors.RESULT_PAIRS[0][1]);
    }
}
