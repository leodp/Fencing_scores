package com.fencing.scores.core.ko;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MixedKODraw {
    public static final class Participant {
        public final String name;
        public final String group;
        public final int p;
        public final int finalPos;

        public Participant(String name, String group, int p, int finalPos) {
            this.name = name;
            this.group = group;
            this.p = p;
            this.finalPos = finalPos;
        }

        public String getName() {
            return name;
        }

        public String getGroup() {
            return group;
        }

        public int getP() {
            return p;
        }

        public int getFinalPos() {
            return finalPos;
        }
    }

    private MixedKODraw() {}

    public static int[] bracketSeeding(int size) {
        if (size <= 1) return new int[]{0};
        if (size == 2) return new int[]{0, 1};

        int[] seeds = new int[]{0, 1};
        for (int round = 2; round <= size / 2; round *= 2) {
            int[] next = new int[round * 2];
            for (int i = 0; i < round; i++) {
                next[i * 2] = seeds[i];
                next[i * 2 + 1] = round * 2 - 1 - seeds[i];
            }
            seeds = next;
        }
        return seeds;
    }

    public static List<Participant> seed(List<Participant> participants, int bracketSize) {
        if (participants.size() > bracketSize) {
            throw new IllegalArgumentException("Bracket is smaller than the participant list");
        }

        List<Participant> byeOrder = new ArrayList<>(participants);
        byeOrder.sort(Comparator.comparingInt((Participant participant) -> participant.p)
            .thenComparingInt(participant -> participant.finalPos));
        int byeCount = bracketSize - participants.size();
        List<Participant> seeded = new ArrayList<>(bracketSize);
        seeded.addAll(byeOrder.subList(0, byeCount));

        List<Participant> active = new ArrayList<>(participants);
        active.removeAll(seeded);
        active.sort(Comparator.comparingInt((Participant participant) -> participant.p)
            .thenComparing(participant -> normalizeGroup(participant.group))
            .thenComparingInt(participant -> participant.finalPos));
        seeded.addAll(active);

        if (byeCount == 0 && hasCompleteFourByFourMix(active)) {
            return seedFourByFourMix(active, bracketSize);
        }

        Map<Participant, Integer> originalRanks = new IdentityHashMap<>();
        for (int i = byeCount; i < seeded.size(); i++) {
            originalRanks.put(seeded.get(i), i);
        }
        balanceBracketMixing(seeded, participants.size(), byeCount, originalRanks, bracketSeeding(bracketSize));
        while (seeded.size() < bracketSize) seeded.add(null);
        return seeded;
    }

    private static boolean hasCompleteFourByFourMix(List<Participant> participants) {
        if (participants.size() != 16) return false;
        Map<String, Integer> groupCounts = new HashMap<>();
        Map<Integer, Integer> rankCounts = new HashMap<>();
        Map<String, java.util.Set<Integer>> ranksByGroup = new HashMap<>();
        for (Participant participant : participants) {
            String group = normalizeGroup(participant.group);
            groupCounts.put(group, groupCounts.getOrDefault(group, 0) + 1);
            rankCounts.put(participant.p, rankCounts.getOrDefault(participant.p, 0) + 1);
            ranksByGroup.computeIfAbsent(group, ignored -> new java.util.HashSet<>()).add(participant.p);
        }
        return groupCounts.size() == 4 && groupCounts.values().stream().allMatch(count -> count == 4)
            && rankCounts.size() == 4 && rankCounts.values().stream().allMatch(count -> count == 4)
            && ranksByGroup.values().stream().allMatch(ranks -> ranks.size() == 4);
    }

    private static List<Participant> seedFourByFourMix(List<Participant> participants, int bracketSize) {
        Map<String, Map<Integer, Participant>> byGroupAndRank = new HashMap<>();
        List<String> groups = new ArrayList<>();
        for (Participant participant : participants) {
            String group = normalizeGroup(participant.group);
            if (!groups.contains(group)) groups.add(group);
            byGroupAndRank.computeIfAbsent(group, ignored -> new HashMap<>()).put(participant.p, participant);
        }
        Collections.sort(groups);
        List<Integer> ranks = new ArrayList<>();
        for (Participant participant : participants) {
            if (!ranks.contains(participant.p)) ranks.add(participant.p);
        }
        Collections.sort(ranks);

        // Each row is {left group, left rank, right group, right rank} in bracket bout order.
        int[][] pairSlots = {
            {1, 0, 2, 3}, {3, 1, 0, 2},
            {2, 0, 1, 3}, {0, 1, 3, 2},
            {0, 0, 3, 3}, {2, 1, 1, 2},
            {3, 0, 0, 3}, {1, 1, 2, 2}
        };
        int[] seeds = bracketSeeding(bracketSize);
        List<Participant> seeded = new ArrayList<>(Collections.nCopies(bracketSize, null));
        for (int bout = 0; bout < pairSlots.length; bout++) {
            int[] slots = pairSlots[bout];
            seeded.set(seeds[bout * 2], byGroupAndRank.get(groups.get(slots[0])).get(ranks.get(slots[1])));
            seeded.set(seeds[bout * 2 + 1], byGroupAndRank.get(groups.get(slots[2])).get(ranks.get(slots[3])));
        }
        return seeded;
    }

    private static void balanceBracketMixing(List<Participant> seeded, int participantCount, int byeCount,
                                             Map<Participant, Integer> originalRanks, int[] seeds) {
        while (true) {
            Score bestScore = score(seeded, participantCount, byeCount, originalRanks, seeds);
            int bestLeft = -1;
            int bestRight = -1;

            for (int left = byeCount; left < participantCount; left++) {
                for (int right = left + 1; right < participantCount; right++) {
                    if (seeded.get(left).p != seeded.get(right).p) continue;
                    Collections.swap(seeded, left, right);
                    Score candidate = score(seeded, participantCount, byeCount, originalRanks, seeds);
                    Collections.swap(seeded, left, right);
                    if (candidate.compareTo(bestScore) < 0) {
                        bestScore = candidate;
                        bestLeft = left;
                        bestRight = right;
                    }
                }
            }

            if (bestLeft < 0) return;
            Collections.swap(seeded, bestLeft, bestRight);
        }
    }

    private static Score score(List<Participant> seeded, int participantCount, int byeCount,
                               Map<Participant, Integer> originalRanks, int[] seeds) {
        int[] roundOverlaps = new int[Integer.numberOfTrailingZeros(seeds.length)];
        int opponentPairScore = 0;
        int rankDisplacement = 0;
        Map<String, Integer> opponentPairCounts = new HashMap<>();

        for (int span = 2, round = 0; span <= seeds.length; span *= 2, round++) {
            int half = span / 2;
            for (int start = 0; start < seeds.length; start += span) {
                java.util.Set<String> leftGroups = groupsInSeedRange(
                    seeded, seeds, start, start + half, participantCount);
                java.util.Set<String> rightGroups = groupsInSeedRange(
                    seeded, seeds, start + half, start + span, participantCount);
                int overlap = 0;
                for (String group : leftGroups) {
                    if (rightGroups.contains(group)) overlap++;
                }
                roundOverlaps[round] += overlap;
                if (round == 0) {
                    if (leftGroups.size() == 1 && rightGroups.size() == 1 && overlap == 0) {
                        String leftGroup = leftGroups.iterator().next();
                        String rightGroup = rightGroups.iterator().next();
                        String pair = leftGroup.compareTo(rightGroup) < 0
                            ? leftGroup + "\u0000" + rightGroup
                            : rightGroup + "\u0000" + leftGroup;
                        opponentPairCounts.put(pair, opponentPairCounts.getOrDefault(pair, 0) + 1);
                    }
                }
            }
        }

        for (Map.Entry<String, Integer> entry : opponentPairCounts.entrySet()) {
            opponentPairScore += entry.getValue() * entry.getValue();
        }
        for (int rank = byeCount; rank < participantCount; rank++) {
            rankDisplacement += Math.abs(originalRanks.get(seeded.get(rank)) - rank);
        }
        return new Score(roundOverlaps, opponentPairScore, rankDisplacement);
    }

    private static java.util.Set<String> groupsInSeedRange(List<Participant> seeded, int[] seeds,
                                                            int start, int end, int participantCount) {
        java.util.Set<String> groups = new java.util.HashSet<>();
        for (int i = start; i < end; i++) {
            int participantIndex = seeds[i];
            if (participantIndex >= participantCount) continue;
            groups.add(normalizeGroup(seeded.get(participantIndex).group));
        }
        return groups;
    }

    private static String normalizeGroup(String group) {
        return group == null || group.trim().isEmpty()
            ? "A" : group.trim().toUpperCase(Locale.ROOT);
    }

    private static final class Score implements Comparable<Score> {
        final int[] roundOverlaps;
        final int opponentPairScore;
        final int rankDisplacement;

        Score(int[] roundOverlaps, int opponentPairScore, int rankDisplacement) {
            this.roundOverlaps = roundOverlaps;
            this.opponentPairScore = opponentPairScore;
            this.rankDisplacement = rankDisplacement;
        }

        @Override
        public int compareTo(Score other) {
            for (int round = 0; round < roundOverlaps.length; round++) {
                int cmp = Integer.compare(roundOverlaps[round], other.roundOverlaps[round]);
                if (cmp != 0) return cmp;
            }
            int cmp = Integer.compare(opponentPairScore, other.opponentPairScore);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(rankDisplacement, other.rankDisplacement);
            return cmp;
        }
    }
}
