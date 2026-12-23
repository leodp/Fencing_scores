package com.fencing.scores.desktop.rounds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RoundSessionTest {
    @Test
    void boutUpdatesBothSidesAndRanking() {
        RoundSession session = new RoundSession();
        session.setName(0, "Alice");
        session.setName(1, "Bob");
        session.recordBout(0, 1, 15, 8);

        assertEquals(15, session.score(0, 1));
        assertEquals(8, session.score(1, 0));
        assertEquals("Alice", session.rankings().get(0).name());
    }

    @Test
    void drawsAreRejected() {
        RoundSession session = new RoundSession();
        assertThrows(IllegalArgumentException.class,
                () -> session.recordBout(0, 1, 12, 12));
    }

    @Test
    void csvRoundTripPreservesNamesAndBout() {
        RoundSession session = new RoundSession();
        session.setName(0, "Alice");
        session.recordBout(0, 1, 15, 9);

        RoundSession restored = new RoundSession();
        restored.loadCsv(session.toCsv());

        assertEquals("Alice", restored.names()[0]);
        assertEquals(15, restored.score(0, 1));
        assertEquals(9, restored.score(1, 0));
    }

    @Test
    void nameClearRemovesBoutAcrossRowAndColumn() {
        RoundSession session = new RoundSession();
        session.setName(0, "Alice");
        session.setName(1, "Bob");
        session.recordBout(0, 1, 15, 9);
        session.clearParticipant(0);

        assertEquals("", session.names()[0]);
        assertEquals(-1, session.score(0, 1));
        assertEquals(-1, session.score(1, 0));
    }

    @Test
    void importedNamesMergeByNameAndPreserveResults() {
        RoundSession source = new RoundSession();
        source.setName(0, "Alice");
        source.setName(1, "Bob");
        source.recordBout(0, 1, 15, 7);

        RoundSession target = new RoundSession();
        target.setName(0, "Bob");
        target.mergeCsv(source.toCsv());

        int alice = -1;
        int bob = -1;
        for (int i = 0; i < target.size(); i++) {
            if ("Alice".equals(target.names()[i])) alice = i;
            if ("Bob".equals(target.names()[i])) bob = i;
        }
        assertEquals(15, target.score(alice, bob));
        assertEquals(7, target.score(bob, alice));
    }

    @Test
    void namedPairIsReadyForBoutEntry() {
        RoundSession session = new RoundSession();
        session.setName(0, "Alice");
        assertTrue(session.activeParticipants().isEmpty()
                || session.activeParticipants().size() == 1);
        session.setName(1, "Bob");
        assertEquals(2, session.activeParticipants().size());
    }
}
