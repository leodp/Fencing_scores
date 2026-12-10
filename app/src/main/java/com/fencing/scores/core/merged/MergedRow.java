package com.fencing.scores.core.merged;

public final class MergedRow {
    public final int nr;
    public final String name;
    public final int matches;
    public final int victories;
    public final int given;
    public final int received;
    public final int index;
    public final int percent;
    public final int p;
    public final String group;
    public final Integer finalPos;

    public MergedRow(int nr, String name, int matches, int victories, int given,
                     int received, int index, int percent, int p, String group,
                     Integer finalPos) {
        this.nr = nr;
        this.name = name;
        this.matches = matches;
        this.victories = victories;
        this.given = given;
        this.received = received;
        this.index = index;
        this.percent = percent;
        this.p = p;
        this.group = group == null || group.trim().isEmpty() ? "A" : group.trim();
        this.finalPos = finalPos;
    }
}
