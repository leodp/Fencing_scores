package com.fencing.scores.core.rounds;

public final class RoundStats {
    public final int index;
    public final int victories;
    public final int boutsWon;
    public final int boutsLost;
    public final int given;
    public final int received;
    public final int indexValue;
    public final int percent;

    public RoundStats(int index, int victories, int boutsWon, int boutsLost,
                      int given, int received) {
        this.index = index;
        this.victories = victories;
        this.boutsWon = boutsWon;
        this.boutsLost = boutsLost;
        this.given = given;
        this.received = received;
        this.indexValue = given - received;
        this.percent = boutsWon + boutsLost > 0
            ? (int) Math.round(100.0 * boutsWon / (boutsWon + boutsLost)) : 0;
    }
}
