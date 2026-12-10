package com.fencing.scores.core.merged;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MergedTable {
    private MergedTable() {}

    public static int columnIndex(String[] header, String name) {
        if (header == null) return -1;
        for (int i = 0; i < header.length; i++) {
            if (header[i].trim().equals(name)) return i;
        }
        return -1;
    }

    public static int countDistinctGroups(String[] header, List<String[]> rows) {
        int groupIndex = columnIndex(header, "Grp");
        if (groupIndex < 0) return 0;
        Set<String> groups = new HashSet<>();
        if (rows != null) {
            for (String[] row : rows) {
                if (row != null && groupIndex < row.length) {
                    String group = row[groupIndex].trim();
                    if (!group.isEmpty()) groups.add(group);
                }
            }
        }
        return groups.size();
    }

    public static Map<Integer, List<MergedRow>> byP(String[] header, List<String[]> rows) {
        int pIndex = columnIndex(header, "P");
        int groupIndex = columnIndex(header, "Grp");
        int finalPosIndex = columnIndex(header, "FinalPos");
        Map<Integer, List<MergedRow>> result = new LinkedHashMap<>();
        if (pIndex < 0 || rows == null) return result;

        int ordinal = 0;
        for (String[] row : rows) {
            ordinal++;
            if (row == null || row.length <= pIndex || row.length < 2) continue;
            String name = row[1].trim();
            if (name.isEmpty()) continue;
            int p;
            try {
                p = Integer.parseInt(row[pIndex].trim());
            } catch (Exception ignored) {
                continue;
            }
            if (p == 0) continue;
            String group = groupIndex >= 0 && groupIndex < row.length ? row[groupIndex].trim() : "A";
            Integer finalPos = null;
            if (finalPosIndex >= 0 && finalPosIndex < row.length) {
                try {
                    finalPos = Integer.parseInt(row[finalPosIndex].trim());
                } catch (Exception ignored) {}
            }
            if (finalPos == null) finalPos = ordinal;
            MergedRow mergedRow = new MergedRow(ordinal, name, 0, 0, 0, 0, 0, 0, p, group, finalPos);
            result.computeIfAbsent(p, ignored -> new ArrayList<>()).add(mergedRow);
        }
        return result;
    }

    public static String[] readHeaderAndRows(Reader reader, List<String[]> rows) throws IOException {
        BufferedReader buffered = new BufferedReader(reader);
        String headerLine = buffered.readLine();
        if (headerLine == null) return null;
        String[] header = headerLine.split(",", -1);
        String line;
        while ((line = buffered.readLine()) != null) {
            String[] row = line.split(",", -1);
            if (row.length >= 2 && row[1] != null && !row[1].trim().isEmpty()) {
                rows.add(row);
            }
        }
        return header;
    }
}
