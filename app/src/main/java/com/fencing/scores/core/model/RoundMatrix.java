package com.fencing.scores.core.model;

public final class RoundMatrix {
    private final int[][] scores;

    public RoundMatrix(int[][] scores) {
        this.scores = copy(scores);
    }

    public int size() {
        return scores == null ? 0 : scores.length;
    }

    public int get(int row, int column) {
        return scores[row][column];
    }

    public int[][] toArray() {
        return copy(scores);
    }

    private static int[][] copy(int[][] source) {
        if (source == null) return new int[0][0];
        int[][] copy = new int[source.length][];
        for (int i = 0; i < source.length; i++) {
            copy[i] = source[i] == null ? null : source[i].clone();
        }
        return copy;
    }
}
