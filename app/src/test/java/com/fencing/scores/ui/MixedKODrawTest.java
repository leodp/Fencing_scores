package com.fencing.scores.ui;

import com.fencing.scores.core.ko.MixedKODraw;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.core.merged.MergedTable;
import com.fencing.scores.core.model.KoMode;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class MixedKODrawTest {
    @Test
    public void koModeFallbackOnlyAppliesToMixRoundsWithOneGroup() {
        assertEquals(KoMode.KO, KoMode.MIX_1_TO_1.fallbackForMergedGroups(1));
        assertEquals(KoMode.MIX_1_TO_2, KoMode.MIX_1_TO_2.fallbackForMergedGroups(2));
        assertEquals(KoMode.QUICK_1_TO_4, KoMode.QUICK_1_TO_4.fallbackForMergedGroups(1));
        assertEquals(KoMode.KO, KoMode.fromId(99));
        assertEquals(5, KoMode.MIX_1_TO_1.id);
    }

    @Test
    public void mergedTableMapsPAndGroupDataWithoutAndroidDependencies() {
        String[] header = {"Nr", "Name", "#", "V", "→", "←", "I", "%", "P", "Grp", "FinalPos"};
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"1", "Alice", "", "", "", "", "", "", "1", "A", "3"});
        rows.add(new String[]{"2", "Bob", "", "", "", "", "", "", "1", "B", "4"});
        rows.add(new String[]{"3", "Carol", "", "", "", "", "", "", "2", "A", "5"});

        Map<Integer, List<MergedRow>> byP = MergedTable.byP(header, rows);
        assertEquals(2, byP.size());
        assertEquals(2, byP.get(1).size());
        assertEquals("A", byP.get(1).get(0).group);
        assertEquals("Bob", byP.get(1).get(1).name);
        assertEquals(Integer.valueOf(5), byP.get(2).get(0).finalPos);
        assertEquals(2, MergedTable.countDistinctGroups(header, rows));
    }

    @Test
    public void mergedGroupCountRequiresAtLeastTwoDistinctGroups() {
        String[] header = {"Nr", "Name", "#", "V", "→", "←", "I", "%", "P", "Grp", "FinalPos"};
        List<String[]> oneGroup = new ArrayList<>();
        oneGroup.add(new String[]{"1", "A1", "", "", "", "", "", "", "1", "A", "1"});
        oneGroup.add(new String[]{"2", "A2", "", "", "", "", "", "", "2", "A", "2"});

        assertEquals(1, KOFragment.countDistinctMergedGroups(header, oneGroup));

        List<String[]> twoGroups = new ArrayList<>(oneGroup);
        twoGroups.add(new String[]{"3", "B1", "", "", "", "", "", "", "1", "B", "3"});
        assertEquals(2, KOFragment.countDistinctMergedGroups(header, twoGroups));
    }

    @Test
    public void twoPoolsUseCrossPoolSeededPairings() {
        List<MixedKODraw.Participant> participants = participants("AB", 4);
        List<String> pairs = realPairs(MixedKODraw.seed(participants, 8), 8);

        assertEquals(java.util.Arrays.asList(
            "A1-B4", "B2-A3", "B1-A4", "A2-B3"), pairs);
    }

    @Test
    public void threePoolsGiveTheExtraByeToTheBestFinalPositionAndBalanceBouts() {
        List<MixedKODraw.Participant> participants = participants("ABC", 4);
        setFinalPos(participants, "B2", 4);
        setFinalPos(participants, "A2", 5);
        setFinalPos(participants, "C2", 6);
        List<MixedKODraw.Participant> seeded = MixedKODraw.seed(participants, 16);
        List<String[]> bouts = bouts(seeded, 16);

        assertEquals(4, byeNames(bouts).size());
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("A1", "B1", "C1", "B2")),
            byeNames(bouts));
        Map<String, Integer> opponentCounts = opponentCounts(bouts);
        assertEquals(java.util.Arrays.asList(1, 1, 2), sortedCounts(opponentCounts));
        for (String[] bout : bouts) {
            if (bout[0] != null && bout[1] != null) {
                assertNotEquals(poolOf(bout[0]), poolOf(bout[1]));
            }
        }
    }

    @Test
    public void fourPoolsAndTwoRanksMixAcrossTheNextRound() {
        List<String[]> bouts = bouts(MixedKODraw.seed(participants("ABCD", 2), 8), 8);

        assertEquals(java.util.Arrays.asList(
            "C1-D2", "B1-A2", "A1-C2", "D1-B2"), pairLabels(bouts));
        for (String[] bout : bouts) {
            assertNotEquals(poolOf(bout[0]), poolOf(bout[1]));
        }
        assertNoSharedPoolsInNextRound(bouts);
    }

    @Test
    public void fourPoolsAndFourRanksUseSymmetricInterleaving() {
        List<String[]> bouts = bouts(MixedKODraw.seed(participants("ABCD", 4), 16), 16);

        assertEquals(java.util.Arrays.asList(
            "B1-C4", "D2-A3", "C1-B4", "A2-D3",
            "A1-D4", "C2-B3", "D1-A4", "B2-C3"), pairLabels(bouts));
        for (String[] bout : bouts) {
            assertNotEquals(poolOf(bout[0]), poolOf(bout[1]));
        }
        assertNoSharedPoolsInNextRound(bouts);
    }

    @Test
    public void supportsEightPoolsAtTheThirtyTwoParticipantLimit() {
        List<String[]> bouts = bouts(MixedKODraw.seed(participants("ABCDEFGH", 4), 32), 32);

        assertEquals(16, bouts.size());
        for (String[] bout : bouts) {
            assertNotEquals(poolOf(bout[0]), poolOf(bout[1]));
        }
        assertNoSharedPoolsInNextRound(bouts);
    }

    private List<MixedKODraw.Participant> participants(String groups, int ranks) {
        List<MixedKODraw.Participant> participants = new ArrayList<>();
        int finalPos = 1;
        for (int p = 1; p <= ranks; p++) {
            for (int i = 0; i < groups.length(); i++) {
                String group = String.valueOf(groups.charAt(i));
                participants.add(new MixedKODraw.Participant(group + p, group, p, finalPos++));
            }
        }
        return participants;
    }

    private void setFinalPos(List<MixedKODraw.Participant> participants, String name, int finalPos) {
        for (int i = 0; i < participants.size(); i++) {
            MixedKODraw.Participant participant = participants.get(i);
            if (participant.name.equals(name)) {
                participants.set(i, new MixedKODraw.Participant(
                    participant.name, participant.group, participant.p, finalPos));
                return;
            }
        }
        fail("Missing participant " + name);
    }

    private List<String> realPairs(List<MixedKODraw.Participant> seeded, int bracketSize) {
        return pairLabels(bouts(seeded, bracketSize));
    }

    private List<String> pairLabels(List<String[]> bouts) {
        List<String> pairs = new ArrayList<>();
        for (String[] bout : bouts) {
            pairs.add(bout[0] + "-" + bout[1]);
        }
        return pairs;
    }

    private void assertNoSharedPoolsInNextRound(List<String[]> bouts) {
        for (int i = 0; i + 1 < bouts.size(); i += 2) {
            java.util.Set<String> left = new java.util.HashSet<>();
            java.util.Set<String> right = new java.util.HashSet<>();
            for (String name : bouts.get(i)) {
                if (name != null) left.add(poolOf(name));
            }
            for (String name : bouts.get(i + 1)) {
                if (name != null) right.add(poolOf(name));
            }
            left.retainAll(right);
            assertTrue("Sibling bouts share pools: " + left, left.isEmpty());
        }
    }

    private List<String[]> bouts(List<MixedKODraw.Participant> seeded, int bracketSize) {
        int[] seeds = MixedKODraw.bracketSeeding(bracketSize);
        List<String[]> bouts = new ArrayList<>();
        for (int i = 0; i + 1 < seeds.length; i += 2) {
            MixedKODraw.Participant p1 = seeded.get(seeds[i]);
            MixedKODraw.Participant p2 = seeded.get(seeds[i + 1]);
            bouts.add(new String[]{
                p1 == null ? null : p1.name,
                p2 == null ? null : p2.name
            });
        }
        return bouts;
    }

    private java.util.Set<String> byeNames(List<String[]> bouts) {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (String[] bout : bouts) {
            if (bout[0] == null && bout[1] != null) names.add(bout[1]);
            if (bout[1] == null && bout[0] != null) names.add(bout[0]);
        }
        return names;
    }

    private Map<String, Integer> opponentCounts(List<String[]> bouts) {
        Map<String, Integer> counts = new HashMap<>();
        for (String[] bout : bouts) {
            if (bout[0] == null || bout[1] == null) continue;
            String group1 = poolOf(bout[0]);
            String group2 = poolOf(bout[1]);
            String key = group1.compareTo(group2) < 0
                ? group1 + group2 : group2 + group1;
            counts.put(key, counts.getOrDefault(key, 0) + 1);
        }
        return counts;
    }

    private List<Integer> sortedCounts(Map<String, Integer> counts) {
        List<Integer> values = new ArrayList<>(counts.values());
        java.util.Collections.sort(values);
        return values;
    }

    private String poolOf(String name) {
        return name.substring(0, 1);
    }
}
