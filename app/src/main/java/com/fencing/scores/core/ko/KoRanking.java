package com.fencing.scores.core.ko;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class KoRanking {
    private KoRanking() {}

    public static Map<String, Integer> progressScores(
            List<List<KoMatch>> rounds,
            Set<String> participants,
            java.util.function.Function<String, String> loserOrWinnerResolver) {
        Map<String, Integer> progress = new HashMap<>();
        for (String participant : participants) {
            progress.put(participant, 1);
        }
        if (rounds == null || rounds.isEmpty()) return progress;

        int totalRounds = rounds.size();
        int lastRound = totalRounds - 1;
        for (int round = 0; round < rounds.size(); round++) {
            for (KoMatch match : rounds.get(round)) {
                if (!match.hasResult() || match.winner == null) continue;
                String winner = match.winner;
                String participant1 = loserOrWinnerResolver.apply(match.participant1);
                String participant2 = loserOrWinnerResolver.apply(match.participant2);
                String loser = winner.equals(participant1) ? participant2 : participant1;

                if (round == lastRound) {
                    if (!"Empty".equals(winner)) progress.put(winner, totalRounds * 2 + 1);
                    if (loser != null && !"Empty".equals(loser)) progress.put(loser, totalRounds * 2);
                } else {
                    if (!"Empty".equals(winner)) progress.put(winner, (round + 1) * 2 + 1);
                    if (loser != null && !"Empty".equals(loser)) progress.put(loser, round * 2);
                }
            }
        }
        return progress;
    }

    public static List<String> rankParticipants(
            List<String> participants,
            Map<String, Integer> progressScores,
            Map<String, Integer> finalPositions) {
        List<String> sorted = new ArrayList<>(participants);
        sorted.sort((left, right) -> {
            int scoreDifference = Integer.compare(
                progressScores.getOrDefault(right, 1),
                progressScores.getOrDefault(left, 1));
            if (scoreDifference != 0) return scoreDifference;
            return Integer.compare(
                finalPositions.getOrDefault(left, Integer.MAX_VALUE),
                finalPositions.getOrDefault(right, Integer.MAX_VALUE));
        });
        return sorted;
    }

    public static List<String> rankStandard(
            List<String> participants,
            List<List<KoMatch>> rounds,
            Map<String, Integer> finalPositions,
            String thirdPlaceWinner,
            String thirdPlaceLoser,
            java.util.function.Function<String, String> resolver) {
        Map<String, Integer> mainLevel = new HashMap<>();
        Map<String, Boolean> lost = new HashMap<>();
        for (String participant : participants) {
            mainLevel.put(participant, 0);
            lost.put(participant, false);
        }
        if (rounds != null) {
            for (int round = 0; round < rounds.size(); round++) {
                for (KoMatch match : rounds.get(round)) {
                    if (!match.hasResult() || match.winner == null) continue;
                    String winner = match.winner;
                    if ("Empty".equals(winner) || !mainLevel.containsKey(winner)) continue;
                    String participant1 = resolver.apply(match.participant1);
                    String participant2 = resolver.apply(match.participant2);
                    String loser = winner.equals(participant1) ? participant2 : participant1;
                    mainLevel.put(winner, Math.max(mainLevel.get(winner), round + 1));
                    if (loser != null && mainLevel.containsKey(loser)) {
                        lost.put(loser, true);
                    }
                }
            }
        }

        List<String> sorted = new ArrayList<>(participants);
        sorted.sort((left, right) -> {
            int levelDifference = Integer.compare(
                mainLevel.getOrDefault(right, 0),
                mainLevel.getOrDefault(left, 0));
            if (levelDifference != 0) return levelDifference;

            boolean leftLost = lost.getOrDefault(left, false);
            boolean rightLost = lost.getOrDefault(right, false);
            if (leftLost != rightLost) return leftLost ? 1 : -1;

            if (left.equals(thirdPlaceWinner) || left.equals(thirdPlaceLoser)
                    || right.equals(thirdPlaceWinner) || right.equals(thirdPlaceLoser)) {
                int leftThird = left.equals(thirdPlaceWinner) ? 0
                    : left.equals(thirdPlaceLoser) ? 1 : 2;
                int rightThird = right.equals(thirdPlaceWinner) ? 0
                    : right.equals(thirdPlaceLoser) ? 1 : 2;
                if (leftThird != rightThird) return Integer.compare(leftThird, rightThird);
            }

            return Integer.compare(
                finalPositions.getOrDefault(left, Integer.MAX_VALUE),
                finalPositions.getOrDefault(right, Integer.MAX_VALUE));
        });
        return sorted;
    }

    public static Set<String> participantsInGroups(List<String[]> seededGroups) {
        Set<String> participants = new LinkedHashSet<>();
        if (seededGroups == null) return participants;
        for (String[] group : seededGroups) {
            if (group == null) continue;
            for (String name : group) {
                if (name != null && !name.trim().isEmpty() && !"Empty".equals(name)) {
                    participants.add(name);
                }
            }
        }
        return participants;
    }
}
