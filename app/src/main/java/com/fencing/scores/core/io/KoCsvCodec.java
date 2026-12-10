package com.fencing.scores.core.io;

import java.util.ArrayList;
import java.util.List;

public final class KoCsvCodec {
    public static final String HEADER =
        "Tree,Round,Match,Participant1,Score1,Participant2,Score2,Winner";

    public static final class MatchRow {
        public final String treeId;
        public final int roundIndex;
        public final int matchIndex;
        public final String participant1;
        public final Integer score1;
        public final String participant2;
        public final Integer score2;
        public final String winner;

        public MatchRow(String treeId, int roundIndex, int matchIndex,
                        String participant1, Integer score1,
                        String participant2, Integer score2, String winner) {
            this.treeId = treeId;
            this.roundIndex = roundIndex;
            this.matchIndex = matchIndex;
            this.participant1 = participant1;
            this.score1 = score1;
            this.participant2 = participant2;
            this.score2 = score2;
            this.winner = winner;
        }
    }

    private KoCsvCodec() {}

    public static List<MatchRow> parseMatchRows(Iterable<String> lines) {
        List<MatchRow> rows = new ArrayList<>();
        if (lines == null) return rows;
        for (String line : lines) {
            if (line == null || line.startsWith("#") || line.startsWith("Tree,")
                    || line.trim().isEmpty()) continue;
            String[] parts = line.split(",", -1);
            if (parts.length < 7) continue;
            try {
                rows.add(new MatchRow(
                    parts[0].trim(),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()),
                    parts[3],
                    parseOptionalScore(parts[4]),
                    parts[5],
                    parseOptionalScore(parts[6]),
                    parts.length > 7 ? parts[7].trim() : ""));
            } catch (Exception ignored) {}
        }
        return rows;
    }

    public static String encodeMatchRow(MatchRow row) {
        if (row == null) return "";
        return row.treeId + "," + row.roundIndex + "," + row.matchIndex + ","
            + csvValue(row.participant1) + "," + scoreValue(row.score1) + ","
            + csvValue(row.participant2) + "," + scoreValue(row.score2) + ","
            + csvValue(row.winner);
    }

    public static Integer parseOptionalScore(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String scoreValue(Integer score) {
        return score == null ? "" : String.valueOf(score);
    }

    private static String csvValue(String value) {
        return value == null ? "" : value;
    }
}
