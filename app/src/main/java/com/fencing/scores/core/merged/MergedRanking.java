package com.fencing.scores.core.merged;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class MergedRanking {
    public static final class Standing {
        public final int rowIndex;
        public final int percent;
        public final int index;
        public final int given;
        public final int received;

        public Standing(int rowIndex, int percent, int index, int given, int received) {
            this.rowIndex = rowIndex;
            this.percent = percent;
            this.index = index;
            this.given = given;
            this.received = received;
        }
    }

    private MergedRanking() {}

    public static int[] performancePositions(List<Standing> standings) {
        int[] positions = new int[standings.size()];
        List<Standing> sorted = new ArrayList<>(standings);
        sorted.sort(mergedPerformanceComparator());
        int position = 1;
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0 && !samePerformance(sorted.get(i - 1), sorted.get(i))) position = i + 1;
            positions[sorted.get(i).rowIndex] = position;
        }
        return positions;
    }

    public static java.util.Map<Integer, Integer> performancePositionsByRow(
            List<Standing> standings) {
        java.util.Map<Integer, Integer> positions = new java.util.LinkedHashMap<>();
        List<Standing> sorted = new ArrayList<>(standings);
        sorted.sort(mergedPerformanceComparator());
        int position = 1;
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0 && !samePerformance(sorted.get(i - 1), sorted.get(i))) position = i + 1;
            positions.put(sorted.get(i).rowIndex, position);
        }
        return positions;
    }

    public static int[] finalPositions(List<Standing> standings, Random random) {
        int[] positions = new int[standings.size()];
        List<Standing> sorted = new ArrayList<>(standings);
        sorted.sort(finalPositionComparator());

        int pos = 1;
        for (int i = 0; i < sorted.size(); ) {
            int j = i + 1;
            while (j < sorted.size() && finalPositionTie(sorted.get(i), sorted.get(j))) j++;
            List<Standing> tieBlock = new ArrayList<>(sorted.subList(i, j));
            if (tieBlock.size() > 1) Collections.shuffle(tieBlock, random);
            for (Standing standing : tieBlock) positions[standing.rowIndex] = pos++;
            i = j;
        }
        return positions;
    }

    public static Map<Integer, List<Standing>> groupStandings(
            List<Standing> standings, Map<String, Integer> nameToGroup,
            String[] names) {
        Map<Integer, List<Standing>> grouped = new LinkedHashMap<>();
        for (Standing standing : standings) {
            if (standing.rowIndex < 0 || standing.rowIndex >= names.length) continue;
            String name = names[standing.rowIndex];
            Integer group = nameToGroup == null ? null : nameToGroup.get(normalizeName(name));
            if (group == null) continue;
            grouped.computeIfAbsent(group, ignored -> new ArrayList<>()).add(standing);
        }
        return grouped;
    }

    public static Comparator<Standing> mergedPerformanceComparator() {
        return Comparator
            .comparingInt((Standing s) -> s.percent).reversed()
            .thenComparing(Comparator.comparingInt((Standing s) -> s.index).reversed())
            .thenComparing(Comparator.comparingInt((Standing s) -> s.given).reversed());
    }

    public static Comparator<Standing> finalPositionComparator() {
        return Comparator
            .comparingInt((Standing s) -> s.percent).reversed()
            .thenComparing(Comparator.comparingInt((Standing s) -> s.index).reversed())
            .thenComparing(Comparator.comparingInt((Standing s) -> s.given).reversed())
            .thenComparing(Comparator.comparingInt((Standing s) -> s.received));
    }

    private static boolean samePerformance(Standing a, Standing b) {
        return a.percent == b.percent && a.index == b.index && a.given == b.given;
    }

    private static boolean finalPositionTie(Standing a, Standing b) {
        return a.percent == b.percent
            && a.index == b.index
            && a.given == b.given
            && a.received == b.received;
    }

    private static String normalizeName(String name) {
        return name == null ? "" : name.trim();
    }
}
