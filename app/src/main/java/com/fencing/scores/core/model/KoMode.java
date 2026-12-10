package com.fencing.scores.core.model;

public enum KoMode {
    KO(0),
    KO_REPECHAGE(1),
    QUICK_1_TO_2(2),
    QUICK_1_TO_4(3),
    QUICK_1_TO_8(4),
    MIX_1_TO_1(5),
    MIX_1_TO_2(6),
    MIX_1_TO_4(7);

    public final int id;

    KoMode(int id) {
        this.id = id;
    }

    public static KoMode fromId(int id) {
        for (KoMode mode : values()) {
            if (mode.id == id) return mode;
        }
        return KO;
    }

    public boolean isMultiGroup() {
        return id >= 2;
    }

    public boolean isQuick() {
        return id >= 2 && id <= 4;
    }

    public boolean isMixRounds() {
        return id >= 5 && id <= 7;
    }

    public KoMode fallbackForMergedGroups(int distinctGroupCount) {
        return isMixRounds() && distinctGroupCount < 2 ? KO : this;
    }
}
