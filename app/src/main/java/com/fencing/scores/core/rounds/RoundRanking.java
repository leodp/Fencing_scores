package com.fencing.scores.core.rounds;

import com.fencing.scores.core.model.RoundMatrix;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class RoundRanking {
    private RoundRanking() {}

    public static List<RoundStats> stats(String[] names, RoundMatrix matrix) {
        List<RoundStats> stats = new ArrayList<>();
        int size = Math.min(names == null ? 0 : names.length, matrix.size());
        int[][] scores = matrix.toArray();
        for (int i = 0; i < size; i++) {
            if (names[i] == null || names[i].trim().isEmpty()) continue;
            int victories = 0, boutsWon = 0, boutsLost = 0, given = 0, received = 0;
            boolean hasBout = false;
            for (int j = 0; j < size; j++) {
                if (i == j || names[j] == null || names[j].trim().isEmpty()) continue;
                int against = scores[i][j];
                int reverse = scores[j][i];
                if (against < 0 || reverse < 0) continue;
                hasBout = true;
                if (against > reverse) {
                    victories++;
                    boutsWon++;
                } else if (against < reverse) {
                    boutsLost++;
                }
                given += against;
                received += reverse;
            }
            if (hasBout) stats.add(new RoundStats(i, victories, boutsWon, boutsLost, given, received));
        }
        return stats;
    }

    public static List<RoundStats> sort(List<RoundStats> input) {
        List<RoundStats> sorted = new ArrayList<>(input);
        sorted.sort(Comparator
            .comparingInt((RoundStats s) -> s.percent).reversed()
            .thenComparing(Comparator.comparingInt((RoundStats s) -> s.indexValue).reversed())
            .thenComparing(Comparator.comparingInt((RoundStats s) -> s.given).reversed()));
        return sorted;
    }

    public static int[] sharedPositions(List<RoundStats> sorted) {
        int[] positions = new int[sorted.size()];
        int position = 1;
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) {
                RoundStats prev = sorted.get(i - 1);
                RoundStats current = sorted.get(i);
                if (!sameRankingKeys(prev, current)) position = i + 1;
            }
            positions[i] = position;
        }
        return positions;
    }

    public static boolean sameRankingKeys(RoundStats a, RoundStats b) {
        return a.percent == b.percent
            && a.indexValue == b.indexValue
            && a.given == b.given;
    }
}
