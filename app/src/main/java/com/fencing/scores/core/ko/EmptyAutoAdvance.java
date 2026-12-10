package com.fencing.scores.core.ko;

import java.util.List;

public final class EmptyAutoAdvance {
    private EmptyAutoAdvance() {}

    public static boolean applyRound1(List<KoMatch> firstRound,
                                      List<KoMatch> secondRound,
                                      String[] participantNames) {
        if (firstRound == null || firstRound.isEmpty() || secondRound == null) return false;
        boolean changed = false;
        for (int i = 0; i < firstRound.size(); i++) {
            KoMatch match = firstRound.get(i);
            String participant1 = KoReference.resolveParticipant(
                participantNames, participantNames == null ? 0 : participantNames.length,
                match.participant1);
            String participant2 = KoReference.resolveParticipant(
                participantNames, participantNames == null ? 0 : participantNames.length,
                match.participant2);
            String winner = null;

            if ("Empty".equals(participant1) && "Empty".equals(participant2)) {
                match.score1 = 0;
                match.score2 = 0;
                winner = "Empty";
            } else if (!"Empty".equals(participant1) && "Empty".equals(participant2)) {
                match.score1 = 15;
                match.score2 = 0;
                winner = participant1;
            } else if ("Empty".equals(participant1) && !"Empty".equals(participant2)) {
                match.score1 = 0;
                match.score2 = 15;
                winner = participant2;
            }

            if (winner == null) continue;
            match.winner = winner;
            int nextIndex = i / 2;
            if (nextIndex >= secondRound.size()) continue;
            KoMatch nextMatch = secondRound.get(nextIndex);
            if (i % 2 == 0 && nextMatch.participant1 != null
                    && nextMatch.participant1.startsWith("W")) {
                nextMatch.participant1 = winner;
                changed = true;
            } else if (i % 2 == 1 && nextMatch.participant2 != null
                    && nextMatch.participant2.startsWith("W")) {
                nextMatch.participant2 = winner;
                changed = true;
            }
        }
        return changed;
    }

    public static boolean applyAllRounds(List<List<KoMatch>> rounds,
                                         String[] participantNames) {
        if (rounds == null || rounds.isEmpty()) return false;
        boolean changed = false;
        if (rounds.size() > 1) {
            changed |= applyRound1(rounds.get(0), rounds.get(1), participantNames);
        }

        for (int roundIndex = 1; roundIndex < rounds.size(); roundIndex++) {
            List<KoMatch> round = rounds.get(roundIndex);
            boolean roundChangedOverall = false;
            boolean roundChanged;
            do {
                roundChanged = false;
                for (int matchIndex = 0; matchIndex < round.size(); matchIndex++) {
                    KoMatch match = round.get(matchIndex);
                    String participant1 = KoReference.resolveParticipant(
                        participantNames, participantNames == null ? 0 : participantNames.length,
                        match.participant1);
                    String participant2 = KoReference.resolveParticipant(
                        participantNames, participantNames == null ? 0 : participantNames.length,
                        match.participant2);

                    if ("Empty".equals(participant1) && !"Empty".equals(participant2)
                            && match.participant2 != null
                            && !match.participant2.startsWith("W")) {
                        match.score1 = 0;
                        match.score2 = 15;
                        match.winner = participant2;
                        roundChanged = true;
                    } else if (!"Empty".equals(participant1) && "Empty".equals(participant2)
                            && match.participant1 != null
                            && !match.participant1.startsWith("W")) {
                        match.score1 = 15;
                        match.score2 = 0;
                        match.winner = participant1;
                        roundChanged = true;
                    } else if ("Empty".equals(participant1) && "Empty".equals(participant2)) {
                        if (match.score1 != 0 || match.score2 != 0
                                || !"Empty".equals(match.winner)) {
                            match.score1 = 0;
                            match.score2 = 0;
                            match.winner = "Empty";
                            roundChanged = true;
                        }
                    }

                    if (match.winner != null && roundIndex + 1 < rounds.size()) {
                        List<KoMatch> nextRound = rounds.get(roundIndex + 1);
                        int nextIndex = matchIndex / 2;
                        if (nextIndex < nextRound.size()) {
                            KoMatch nextMatch = nextRound.get(nextIndex);
                            if (matchIndex % 2 == 0
                                    && nextMatch.participant1 != null
                                    && nextMatch.participant1.startsWith("W")) {
                                nextMatch.participant1 = match.winner;
                                roundChanged = true;
                            } else if (matchIndex % 2 == 1
                                    && nextMatch.participant2 != null
                                    && nextMatch.participant2.startsWith("W")) {
                                nextMatch.participant2 = match.winner;
                                roundChanged = true;
                            }
                        }
                    }
                    roundChangedOverall |= roundChanged;
                }
            } while (roundChanged);
            changed |= roundChangedOverall;
        }
        return changed;
    }
}
