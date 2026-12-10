package com.fencing.scores.core.io;

import com.fencing.scores.core.merged.MergedRow;

import java.util.List;
import java.util.ArrayList;

public final class MergedCsvCodec {
    public static final String HEADER =
        "Nr,Name,#,V,→,←,I,%,P,Grp,FinalPos";

    private MergedCsvCodec() {}

    public static String encode(List<MergedRow> rows) {
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (MergedRow row : rows) {
            if (row == null) continue;
            csv.append(row.nr).append(',')
                .append(escape(row.name)).append(',')
                .append(row.matches).append(',')
                .append(row.victories).append(',')
                .append(row.given).append(',')
                .append(row.received).append(',')
                .append(row.index).append(',')
                .append(row.percent).append(',')
                .append(row.p).append(',')
                .append(escape(row.group)).append(',')
                .append(row.finalPos == null ? "" : row.finalPos)
                .append('\n');
        }
        return csv.toString();
    }

    public static List<MergedRow> parse(String csv) {
        List<MergedRow> rows = new ArrayList<>();
        if (csv == null) return rows;
        String[] lines = csv.replace("\r", "").split("\n", -1);
        if (lines.length < 1 || !HEADER.equals(lines[0].trim())) return rows;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) continue;
            String[] fields = lines[i].split(",", -1);
            if (fields.length != 11) continue;
            try {
                Integer finalPos = fields[10].trim().isEmpty()
                    ? null : Integer.parseInt(fields[10].trim());
                rows.add(new MergedRow(
                    Integer.parseInt(fields[0].trim()),
                    fields[1].replace("\"\"", "\""),
                    Integer.parseInt(fields[2].trim()),
                    Integer.parseInt(fields[3].trim()),
                    Integer.parseInt(fields[4].trim()),
                    Integer.parseInt(fields[5].trim()),
                    Integer.parseInt(fields[6].trim()),
                    Integer.parseInt(fields[7].trim()),
                    Integer.parseInt(fields[8].trim()),
                    fields[9].trim(),
                    finalPos));
            } catch (Exception ignored) {}
        }
        return rows;
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("\"", "\"\"");
    }
}
