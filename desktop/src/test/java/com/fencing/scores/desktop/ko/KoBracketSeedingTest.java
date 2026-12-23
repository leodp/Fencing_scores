package com.fencing.scores.desktop.ko;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.fencing.scores.core.ko.MixedKODraw;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class KoBracketSeedingTest {
    @Test
    void fiveParticipantsPairEachByeWithARealParticipant() {
        int size = 8;
        List<String> names = new ArrayList<>(List.of(
                "1", "2", "3", "4", "5"));
        while (names.size() < size) names.add("Empty");
        int[] seeds = MixedKODraw.bracketSeeding(size);

        int emptyEmpty = 0;
        for (int match = 0; match < size / 2; match++) {
            String left = names.get(seeds[match * 2]);
            String right = names.get(seeds[match * 2 + 1]);
            if ("Empty".equals(left) && "Empty".equals(right)) emptyEmpty++;
        }

        assertEquals(0, emptyEmpty);
        assertNotEquals(names.get(seeds[0]), names.get(seeds[1]));
    }
}
