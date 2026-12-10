package com.fencing.scores.core.ko;

public final class KoReference {
    private KoReference() {}

    public static boolean isTreeReference(String value) {
        return value != null
            && (value.startsWith("W") || value.startsWith("L")
                || value.startsWith("MW") || value.startsWith("LW")
                || value.startsWith("LBW"));
    }

    public static boolean isWinnerReference(String value) {
        return value != null && (value.startsWith("W") || value.startsWith("MW"));
    }

    public static boolean isLoserReference(String value) {
        return value != null && (value.startsWith("L") || value.startsWith("LW")
            || value.startsWith("LBW"));
    }

    public static String resolveParticipant(String[] bracket, int bracketSize,
                                            String reference) {
        if (reference == null || reference.trim().isEmpty()) return "Empty";
        String token = reference.trim();
        if ("Empty".equalsIgnoreCase(token)) return "Empty";
        if (!token.matches("\\d+")) return token;
        try {
            int slot = Integer.parseInt(token);
            int index = slot - 1;
            if (index >= 0 && bracket != null && index < bracketSize
                    && index < bracket.length) {
                return bracket[index];
            }
        } catch (Exception ignored) {}
        return "Empty";
    }

    public static String advanceWinner(KoMatch match) {
        if (!match.hasResult()) return null;
        if (match.score1 > match.score2) return match.participant1;
        if (match.score2 > match.score1) return match.participant2;
        return null;
    }
}
