package com.fencing.scores.core.ko;

public final class KoMatch {
    public final int roundIndex;
    public final int matchIndex;
    public String participant1;
    public String participant2;
    public String winner;
    public int score1;
    public int score2;
    public boolean isLosers;
    public String treeId;
    public int displayColumn;

    public KoMatch(int roundIndex, int matchIndex, String participant1, String participant2) {
        this.roundIndex = roundIndex;
        this.matchIndex = matchIndex;
        this.participant1 = participant1;
        this.participant2 = participant2;
        this.score1 = -1;
        this.score2 = -1;
        this.treeId = "R1";
    }

    public boolean hasResult() {
        return score1 >= 0 && score2 >= 0;
    }
}
