package com.fencing.scores.core.io;

import java.util.ArrayList;
import java.util.List;

public final class RoundCsvCodec {
    public static final class RoundRow {
        public final int number;
        public final String name;
        public final int[] scores;
        public final String victories;
        public final String given;
        public final String received;
        public final String index;
        public final String percent;
        public final String p;

        public RoundRow(int number, String name, int[] scores,
                        String victories, String given, String received,
                        String index, String percent, String p) {
            this.number = number;
            this.name = name;
            this.scores = scores == null ? new int[0] : scores.clone();
            this.victories = victories;
            this.given = given;
            this.received = received;
            this.index = index;
            this.percent = percent;
            this.p = p;
        }
    }

    private RoundCsvCodec() {}

    public static String roundBackupHeader(int participantCount) {
        StringBuilder header = new StringBuilder("Nr,Name");
        for (int i = 1; i <= participantCount; i++) {
            header.append(',').append(i);
        }
        header.append(",V,→,←,I,%,P");
        return header.toString();
    }

    public static boolean isValidParticipantCount(int participantCount) {
        return participantCount >= 5 && participantCount <= 128;
    }

    public static List<RoundRow> parse(String csv) {
        List<RoundRow> rows = new ArrayList<>();
        if (csv == null) return rows;
        String[] lines = csv.replace("\r", "").split("\n", -1);
        if (lines.length < 2) return rows;
        String[] header = lines[0].split(",", -1);
        if (header.length < 10 || !"Nr".equals(header[0]) || !"Name".equals(header[1])) {
            return rows;
        }
        int participantCount = header.length - 8;
        if (!isValidParticipantCount(participantCount)) return rows;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            String[] fields = lines[i].split(",", -1);
            if (fields.length < participantCount + 8) continue;
            try {
                int number = Integer.parseInt(fields[0].trim());
                int[] scores = new int[participantCount];
                for (int column = 0; column < participantCount; column++) {
                    String score = fields[column + 2].trim();
                    if (score.isEmpty()) scores[column] = -1;
                    else if (score.equalsIgnoreCase("X") && number == column + 1) scores[column] = -1;
                    else scores[column] = Integer.parseInt(score);
                }
                int stats = participantCount + 2;
                rows.add(new RoundRow(number, fields[1].trim(), scores,
                    fields[stats], fields[stats + 1], fields[stats + 2],
                    fields[stats + 3], fields[stats + 4], fields[stats + 5]));
            } catch (Exception ignored) {}
        }
        return rows;
    }
}
