package com.fencing.scores.core.session;

import java.util.ArrayList;
import java.util.List;

public final class SessionContract {
    public static final String CRASH_MARKER_FILE = "CRASH.txt";
    public static final String LEGACY_ROUND_BACKUP_FILE = "Fencing_backup.csv";
    public static final String ROUND_BACKUP_PREFIX = "Fencing_backup_R";
    public static final String MERGED_BACKUP_FILE = "Merged_backup.csv";
    public static final String KO_BACKUP_FILE = "KO_backup.csv";

    private SessionContract() {}

    public static String roundBackupFilename(int roundCode) {
        return roundCode <= 1
            ? LEGACY_ROUND_BACKUP_FILE
            : ROUND_BACKUP_PREFIX + roundCode + ".csv";
    }

    public static List<String> allBackupFilenames(int roundCount) {
        List<String> files = new ArrayList<>();
        files.add(LEGACY_ROUND_BACKUP_FILE);
        int count = Math.max(0, roundCount);
        for (int round = 2; round <= count; round++) {
            files.add(roundBackupFilename(round));
        }
        files.add(MERGED_BACKUP_FILE);
        files.add(KO_BACKUP_FILE);
        return files;
    }

    public static boolean shouldWriteBackup(boolean cleanExitInProgress) {
        return !cleanExitInProgress;
    }
}
