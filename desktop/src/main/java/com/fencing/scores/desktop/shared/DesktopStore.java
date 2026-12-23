package com.fencing.scores.desktop.shared;

import com.fencing.scores.core.io.MergedCsvCodec;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.desktop.platform.DesktopPaths;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class DesktopStore {
    private final ObservableList<MergedRow> mergedRows =
            FXCollections.observableArrayList();
    private final ObservableList<String> finalRankings =
            FXCollections.observableArrayList();
    private final IntegerProperty roundOneColorIndex = new SimpleIntegerProperty(0);

    public ObservableList<MergedRow> mergedRows() {
        return mergedRows;
    }

    public ObservableList<String> finalRankings() {
        return finalRankings;
    }

    public IntegerProperty roundOneColorIndexProperty() {
        return roundOneColorIndex;
    }

    public int roundOneColorIndex() {
        return roundOneColorIndex.get();
    }

    public void cycleRoundOneColor() {
        roundOneColorIndex.set((roundOneColorIndex.get() + 1) % 6);
    }

    public void setMergedRows(List<MergedRow> rows) {
        mergedRows.setAll(rows);
        saveMergedBackup();
    }

    public void setFinalRankings(List<String> names) {
        finalRankings.setAll(names);
    }

    public Path mergedBackup() {
        return DesktopPaths.appStateDirectory().resolve("Merged_backup.csv");
    }

    public Path koBackup() {
        return DesktopPaths.appStateDirectory().resolve("KO_backup.csv");
    }

    public void saveMergedBackup() {
        try {
            Files.createDirectories(mergedBackup().getParent());
            Files.writeString(mergedBackup(), MergedCsvCodec.encode(mergedRows));
        } catch (IOException ignored) {
        }
    }
}
