package com.fencing.scores.desktop.rounds;

import com.fencing.scores.core.session.SessionContract;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.fencing.scores.core.merged.MergedRow;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;

public final class RoundsWorkbook {
    public static final int MIN_ROUNDS = 1;
    public static final int MAX_ROUNDS = 5;

    private final List<RoundSession> rounds = new ArrayList<>();
    private final Path storageDirectory;
    private int activeRound;

    public RoundsWorkbook(Path storageDirectory) {
        this.storageDirectory = storageDirectory;
        rounds.add(new RoundSession());
        activeRound = 1;
    }

    public Path storageDirectory() {
        return storageDirectory;
    }

    public RoundSession current() {
        return rounds.get(activeRound - 1);
    }

    public int activeRound() {
        return activeRound;
    }

    public int roundCount() {
        return rounds.size();
    }

    public void switchTo(int round) {
        if (round >= 1 && round <= rounds.size()) activeRound = round;
    }

    public void setRoundCount(int count) {
        int desired = Math.max(MIN_ROUNDS, Math.min(MAX_ROUNDS, count));
        while (rounds.size() < desired) {
            RoundSession added = new RoundSession();
            if (!rounds.isEmpty()) added.resizeFrom(current());
            rounds.add(added);
        }
        while (rounds.size() > desired) {
            rounds.remove(rounds.size() - 1);
        }
        if (activeRound > desired) activeRound = desired;
    }

    public void addParticipant() {
        for (RoundSession round : rounds) round.addParticipant();
    }

    public void removeParticipant() {
        for (RoundSession round : rounds) round.removeParticipant();
    }

    public void synchronizeParticipantCount() {
        for (RoundSession round : rounds) {
            if (round != current()) round.resizeFrom(current());
        }
    }

    public void clearParticipantAcrossRounds(int participant) {
        for (RoundSession round : rounds) round.clearParticipant(participant);
    }

    public Path backupPath(int round) {
        return storageDirectory.resolve(SessionContract.roundBackupFilename(round));
    }

    public void saveCurrentBackup() throws IOException {
        Files.createDirectories(storageDirectory);
        Files.writeString(backupPath(activeRound), current().toCsv());
    }

    public void saveAllBackups() throws IOException {
        Files.createDirectories(storageDirectory);
        for (int round = 1; round <= rounds.size(); round++) {
            Files.writeString(backupPath(round), rounds.get(round - 1).toCsv());
        }
    }

    public int restoreAvailableBackups() throws IOException {
        int restored = 0;
        for (int round = 1; round <= MAX_ROUNDS; round++) {
            Path backup = backupPath(round);
            if (!Files.isRegularFile(backup)) continue;
            String csv = Files.readString(backup);
            while (rounds.size() < round) rounds.add(new RoundSession());
            rounds.get(round - 1).loadCsv(csv);
            restored++;
        }
        if (rounds.isEmpty()) rounds.add(new RoundSession());
        if (rounds.size() > 1) {
            int largest = rounds.stream().mapToInt(RoundSession::size).max().orElse(current().size());
            for (RoundSession round : rounds) round.resizeTo(largest);
        }
        if (activeRound > rounds.size()) activeRound = rounds.size();
        return restored;
    }

    public boolean hasCurrentBackup() {
        return Files.isRegularFile(backupPath(activeRound));
    }

    public void cleanBackupsAfterRoundCountChange(int oldCount) throws IOException {
        for (int round = roundCount() + 1; round <= Math.max(oldCount, MAX_ROUNDS); round++) {
            Files.deleteIfExists(backupPath(round));
        }
    }

    public String roundLabel() {
        return activeRound + "R";
    }

    public List<MergedRow> aggregateMergedRows() {
        List<MergedRow> rows = new ArrayList<>();
        List<List<Integer>> groups = buildRoundGroups();
        int groupIndex = 0;
        for (List<Integer> groupRounds : groups) {
            String group = groupLabel(groupIndex++);
            Map<String, int[]> totals = new LinkedHashMap<>();
            for (int roundCode : groupRounds) {
                for (RoundSession.AggregateRow row : rounds.get(roundCode - 1).aggregateRows()) {
                    int[] value = totals.computeIfAbsent(row.name(),
                            ignored -> new int[6]);
                    value[0] += row.matches();
                    value[1] += row.victories();
                    value[2] += row.given();
                    value[3] += row.received();
                    value[4] += row.wins();
                    value[5] += row.losses();
                }
            }
            int nr = rows.size() + 1;
            for (Map.Entry<String, int[]> entry : totals.entrySet()) {
                int[] value = entry.getValue();
                int percent = value[4] + value[5] == 0
                        ? 0 : (int) Math.round(100.0 * value[4] / (value[4] + value[5]));
                rows.add(new MergedRow(nr++, entry.getKey(), value[0], value[1],
                        value[2], value[3], value[2] - value[3], percent, 0,
                        group, rows.size() + 1));
            }
        }
        return rows;
    }

    private List<List<Integer>> buildRoundGroups() {
        List<Set<String>> participantSets = new ArrayList<>();
        for (RoundSession round : rounds) {
            Set<String> participants = new LinkedHashSet<>();
            for (String name : round.names()) {
                if (name != null && !name.isBlank()) participants.add(name.trim());
            }
            participantSets.add(participants);
        }

        for (int left = 0; left < participantSets.size(); left++) {
            for (int right = left + 1; right < participantSets.size(); right++) {
                Set<String> first = participantSets.get(left);
                Set<String> second = participantSets.get(right);
                if (first.equals(second)) continue;
                if (!java.util.Collections.disjoint(first, second)) {
                    List<Integer> allRounds = new ArrayList<>();
                    for (int round = 1; round <= rounds.size(); round++) allRounds.add(round);
                    return List.of(allRounds);
                }
            }
        }

        List<List<Integer>> groups = new ArrayList<>();
        boolean[] assigned = new boolean[rounds.size()];
        for (int left = 0; left < rounds.size(); left++) {
            if (assigned[left]) continue;
            List<Integer> group = new ArrayList<>();
            group.add(left + 1);
            assigned[left] = true;
            for (int right = left + 1; right < rounds.size(); right++) {
                if (!assigned[right] && participantSets.get(left).equals(participantSets.get(right))) {
                    group.add(right + 1);
                    assigned[right] = true;
                }
            }
            groups.add(group);
        }
        return groups;
    }

    private String groupLabel(int groupIndex) {
        return String.valueOf((char) ('A' + groupIndex));
    }

    public void clearAllBackups() throws IOException {
        for (String filename : SessionContract.allBackupFilenames(MAX_ROUNDS)) {
            Files.deleteIfExists(storageDirectory.resolve(filename));
        }
    }

    public void markRunning() throws IOException {
        Files.createDirectories(storageDirectory);
        Files.writeString(storageDirectory.resolve(SessionContract.CRASH_MARKER_FILE), "running");
    }

    public void markCleanExit() throws IOException {
        Files.deleteIfExists(storageDirectory.resolve(SessionContract.CRASH_MARKER_FILE));
    }

    public Path crashMarker() {
        return storageDirectory.resolve(SessionContract.CRASH_MARKER_FILE);
    }
}
