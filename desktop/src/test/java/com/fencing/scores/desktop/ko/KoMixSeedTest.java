package com.fencing.scores.desktop.ko;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.fencing.scores.core.ko.MixedKODraw;
import java.util.List;
import org.junit.jupiter.api.Test;

class KoMixSeedTest {
    @Test
    void seededOpeningPairsAvoidSameGroupWhenPossible() {
        List<MixedKODraw.Participant> participants = List.of(
                new MixedKODraw.Participant("A1", "A", 1, 1),
                new MixedKODraw.Participant("B1", "B", 1, 2),
                new MixedKODraw.Participant("A2", "A", 2, 3),
                new MixedKODraw.Participant("B2", "B", 2, 4));
        List<MixedKODraw.Participant> seeded = MixedKODraw.seed(participants, 4);
        int[] bracket = MixedKODraw.bracketSeeding(4);
        for (int match = 0; match < 2; match++) {
            String left = seeded.get(bracket[match * 2]).group;
            String right = seeded.get(bracket[match * 2 + 1]).group;
            assertNotEquals(left, right);
        }
    }
}
