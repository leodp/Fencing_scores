package com.fencing.scores.desktop.platform;

import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;

public final class JavaFxWindowAreaProvider implements WindowAreaProvider {
    @Override
    public WindowArea primaryUsableArea() {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        return new WindowArea(
                bounds.getMinX(),
                bounds.getMinY(),
                bounds.getWidth(),
                bounds.getHeight());
    }
}
