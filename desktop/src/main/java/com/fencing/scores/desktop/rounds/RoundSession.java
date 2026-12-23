package com.fencing.scores.desktop.rounds;

import com.fencing.scores.core.io.RoundCsvCodec;
import com.fencing.scores.core.model.RoundMatrix;
import com.fencing.scores.core.rounds.RoundRanking;
import com.fencing.scores.core.rounds.RoundStats;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Comparator;

public final class RoundSession {
    private static final int DEFAULT_PARTICIPANTS = 10;
    private static final int MIN_PARTICIPANTS = 5;
    private static final int MAX_PARTICIPANTS = 128;

    private String[] names;
    private int[][] scores;
    private int colorCycleIndex;

    public RoundSession() {
        reset(DEFAULT_PARTICIPANTS);
    }

    public void reset(int participantCount) {
        int count = Math.max(MIN_PARTICIPANTS, Math.min(MAX_PARTICIPANTS, participantCount));
        names = new String[count];
        scores = new int[count][count];
        for (int i = 0; i < count; i++) {
            names[i] = "";
            Arrays.fill(scores[i], -1);
        }
        colorCycleIndex = 0;
    }

    public int size() {
        return names.length;
    }

    public int colorCycleIndex() {
        return colorCycleIndex;
    }

    public void cycleColor() {
        colorCycleIndex = (colorCycleIndex + 1) % 6;
    }

    public void addParticipant() {
        if (size() >= MAX_PARTICIPANTS) return;
        resize(size() + 1);
    }

    public void removeParticipant() {
        if (size() <= MIN_PARTICIPANTS) return;
        resize(size() - 1);
    }

    private void resize(int newSize) {
        String[] oldNames = names;
        int[][] oldScores = scores;
        names = new String[newSize];
        scores = new int[newSize][newSize];
        for (int i = 0; i < newSize; i++) {
            Arrays.fill(scores[i], -1);
            if (i < oldNames.length) {
                names[i] = oldNames[i];
                System.arraycopy(oldScores[i], 0, scores[i], 0, newSize <= oldScores[i].length
                        ? newSize : oldScores[i].length);
            } else {
                names[i] = "";
            }
        }
    }

    void resizeFrom(RoundSession other) {
        resize(other.size());
    }

    void resizeTo(int newSize) {
        resize(newSize);
    }

    public String[] names() {
        return names.clone();
    }

    public void setName(int index, String name) {
        names[index] = name == null ? "" : name.trim();
    }

    public void clearParticipant(int index) {
        if (index < 0 || index >= size()) return;
        names[index] = "";
        for (int i = 0; i < size(); i++) {
            scores[index][i] = -1;
            scores[i][index] = -1;
        }
    }

    public int score(int fencer, int opponent) {
        return scores[fencer][opponent];
    }

    public void recordBout(int fencer, int opponent, int first, int second) {
        if (fencer == opponent) return;
        if (first < 0 || first > 15 || second < 0 || second > 15) {
            throw new IllegalArgumentException("Scores must be between 0 and 15.");
        }
        if (first == second) {
            throw new IllegalArgumentException("A fencing bout cannot end in a draw.");
        }
        scores[fencer][opponent] = first;
        scores[opponent][fencer] = second;
    }

    public void clearBout(int fencer, int opponent) {
        if (fencer == opponent) return;
        scores[fencer][opponent] = -1;
        scores[opponent][fencer] = -1;
    }

    public List<RankingRow> rankings() {
        List<RoundStats> sorted = RoundRanking.sort(
                RoundRanking.stats(names, new RoundMatrix(scores)));
        int[] positions = RoundRanking.sharedPositions(sorted);
        List<RankingRow> rows = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            RoundStats stats = sorted.get(i);
            rows.add(new RankingRow(
                    positions[i],
                    names[stats.index],
                    stats.victories,
                    stats.given,
                    stats.received,
                    stats.indexValue,
                    stats.percent));
        }
        return rows;
    }

    public Map<Integer, RankingRow> rankingsByParticipant() {
        List<RoundStats> sorted = RoundRanking.sort(
                RoundRanking.stats(names, new RoundMatrix(scores)));
        int[] positions = RoundRanking.sharedPositions(sorted);
        Map<Integer, RankingRow> result = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            RoundStats stats = sorted.get(i);
            result.put(stats.index, new RankingRow(
                    positions[i],
                    names[stats.index],
                    stats.victories,
                    stats.given,
                    stats.received,
                    stats.indexValue,
                    stats.percent));
        }
        return result;
    }

    public boolean sortByName(boolean ascending) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < size(); i++) order.add(i);
        Comparator<Integer> namedFirst = Comparator
                .comparingInt((Integer i) -> names[i] == null || names[i].isBlank() ? 1 : 0)
                .thenComparing(i -> names[i] == null ? "" : names[i], String.CASE_INSENSITIVE_ORDER);
        order.sort(ascending ? namedFirst : namedFirst.reversed());
        reorder(order);
        return true;
    }

    public void sortByPosition(boolean ascending) {
        Map<Integer, RankingRow> ranking = rankingsByParticipant();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < size(); i++) order.add(i);
        Comparator<Integer> ranked = Comparator
                .comparingInt((Integer i) -> ranking.containsKey(i) ? 0 : 1)
                .thenComparingInt(i -> ranking.containsKey(i)
                        ? ranking.get(i).position() : Integer.MAX_VALUE)
                .thenComparing((Integer i) -> names[i] == null ? "" : names[i],
                        String.CASE_INSENSITIVE_ORDER);
        order.sort(ascending ? ranked : ranked.reversed());
        reorder(order);
    }

    private void reorder(List<Integer> order) {
        String[] oldNames = names;
        int[][] oldScores = scores;
        names = new String[size()];
        scores = new int[size()][size()];
        for (int row = 0; row < size(); row++) {
            names[row] = oldNames[order.get(row)];
            for (int column = 0; column < size(); column++) {
                scores[row][column] = oldScores[order.get(row)][order.get(column)];
            }
        }
    }

    public String toCsv() {
        StringBuilder csv = new StringBuilder(
                RoundCsvCodec.roundBackupHeader(names.length)).append('\n');
        Map<Integer, RankingRow> ranks = rankingsByParticipant();
        for (int i = 0; i < names.length; i++) {
            RankingRow rank = ranks.get(i);
            csv.append(i + 1).append(',').append(names[i]);
            for (int j = 0; j < names.length; j++) {
                csv.append(',');
                if (i == j) csv.append('X');
                else if (scores[i][j] >= 0) csv.append(scores[i][j]);
            }
            csv.append(',')
                    .append(rank == null ? "" : rank.victories())
                    .append(',')
                    .append(rank == null ? "" : rank.given())
                    .append(',')
                    .append(rank == null ? "" : rank.received())
                    .append(',')
                    .append(rank == null ? "" : rank.index())
                    .append(',')
                    .append(rank == null ? "" : rank.percent())
                    .append(',')
                    .append(rank == null ? "" : rank.position())
                    .append('\n');
        }
        return csv.toString();
    }

    public String toQrText() {
        StringBuilder text = new StringBuilder("ROUND_DATA\n")
                .append(size()).append('\n');
        for (int i = 0; i < size(); i++) {
            if (i > 0) text.append(',');
            text.append(names[i] == null ? "" : names[i]);
        }
        text.append('\n');
        for (int i = 0; i < size(); i++) {
            for (int j = 0; j < size(); j++) {
                if (j > 0) text.append(',');
                text.append(scores[i][j]);
            }
            text.append('\n');
        }
        text.append('P');
        Map<Integer, RankingRow> positions = rankingsByParticipant();
        for (int i = 0; i < size(); i++) {
            RankingRow row = positions.get(i);
            text.append(',').append(row == null ? "" : row.position());
        }
        return text.append('\n').toString();
    }

    public void loadQrText(String text) {
        String[] lines = text.replace("\r", "").split("\n", -1);
        if (lines.length < 4 || !"ROUND_DATA".equals(lines[0].trim())) {
            throw new IllegalArgumentException("The QR code does not contain Round data.");
        }
        int count = Integer.parseInt(lines[1].trim());
        if (count < MIN_PARTICIPANTS || count > MAX_PARTICIPANTS) {
            throw new IllegalArgumentException("The QR round contains an invalid participant count.");
        }
        reset(count);
        String[] loadedNames = lines[2].split(",", -1);
        for (int i = 0; i < count; i++) {
            names[i] = i < loadedNames.length ? loadedNames[i].trim() : "";
        }
        for (int i = 0; i < count; i++) {
            String[] values = lines[3 + i].split(",", -1);
            for (int j = 0; j < count; j++) {
                scores[i][j] = j < values.length
                        ? Integer.parseInt(values[j].trim()) : -1;
            }
        }
    }

    public void loadCsv(String csv) {
        List<RoundCsvCodec.RoundRow> rows = RoundCsvCodec.parse(csv);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("The selected file is not a valid Round CSV.");
        }
        int count = rows.get(0).scores.length;
        reset(count);
        for (int i = 0; i < Math.min(count, rows.size()); i++) {
            RoundCsvCodec.RoundRow row = rows.get(i);
            int index = Math.max(0, Math.min(count - 1, row.number - 1));
            names[index] = row.name;
            scores[index] = row.scores.clone();
        }
        for (int i = 0; i < count; i++) scores[i][i] = -1;
    }

    public void mergeCsv(String csv) {
        List<RoundCsvCodec.RoundRow> rows = RoundCsvCodec.parse(csv);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("The selected file is not a valid Round CSV.");
        }
        List<String> mergedNames = new ArrayList<>();
        for (String name : names) {
            if (name != null && !name.isBlank() && !mergedNames.contains(name)) {
                mergedNames.add(name);
            }
        }
        Map<String, Integer> loadedIndices = new HashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            String name = rows.get(i).name == null ? "" : rows.get(i).name.trim();
            if (!name.isEmpty()) {
                loadedIndices.putIfAbsent(name, i);
                if (!mergedNames.contains(name)) mergedNames.add(name);
            }
        }
        if (mergedNames.size() > MAX_PARTICIPANTS) {
            throw new IllegalArgumentException("The merged round would exceed " + MAX_PARTICIPANTS + " participants.");
        }

        String[] oldNames = names;
        int[][] oldScores = scores;
        names = new String[Math.max(MIN_PARTICIPANTS, mergedNames.size())];
        scores = new int[names.length][names.length];
        for (int i = 0; i < size(); i++) Arrays.fill(scores[i], -1);
        for (int i = 0; i < names.length; i++) names[i] = i < mergedNames.size() ? mergedNames.get(i) : "";

        Map<String, Integer> oldIndices = new HashMap<>();
        for (int i = 0; i < oldNames.length; i++) {
            if (oldNames[i] != null && !oldNames[i].isBlank()) oldIndices.put(oldNames[i], i);
        }
        for (int i = 0; i < size(); i++) {
            Integer oldI = oldIndices.get(names[i]);
            Integer loadedI = loadedIndices.get(names[i]);
            for (int j = 0; j < size(); j++) {
                Integer oldJ = oldIndices.get(names[j]);
                Integer loadedJ = loadedIndices.get(names[j]);
                if (oldI != null && oldJ != null) {
                    scores[i][j] = oldScores[oldI][oldJ];
                }
                if (loadedI != null && loadedJ != null) {
                    scores[i][j] = rows.get(loadedI).scores[loadedJ];
                }
            }
        }
    }

    public List<Integer> activeParticipants() {
        List<Integer> active = new ArrayList<>();
        for (int i = 0; i < size(); i++) {
            if (names[i] != null && !names[i].isBlank()) active.add(i);
        }
        return active;
    }

    public boolean hasBout(int first, int second) {
        return scores[first][second] >= 0 && scores[second][first] >= 0;
    }

    public boolean shouldHighlightRemainingBouts() {
        List<Integer> active = activeParticipants();
        int total = active.size() * (active.size() - 1) / 2;
        int missing = 0;
        for (int i = 0; i < active.size(); i++) {
            for (int j = i + 1; j < active.size(); j++) {
                if (!hasBout(active.get(i), active.get(j))) missing++;
            }
        }
        return total > 0 && missing > 0 && missing * 100.0 / total <= 35.0;
    }

    public List<AggregateRow> aggregateRows() {
        List<AggregateRow> rows = new ArrayList<>();
        for (int fencer = 0; fencer < size(); fencer++) {
            if (names[fencer] == null || names[fencer].isBlank()) continue;
            int matches = 0;
            int victories = 0;
            int given = 0;
            int received = 0;
            int wins = 0;
            int losses = 0;
            for (int opponent = 0; opponent < size(); opponent++) {
                if (opponent == fencer || scores[fencer][opponent] < 0
                        || scores[opponent][fencer] < 0) continue;
                matches++;
                given += scores[fencer][opponent];
                received += scores[opponent][fencer];
                if (scores[fencer][opponent] > scores[opponent][fencer]) {
                    victories++;
                    wins++;
                } else if (scores[fencer][opponent] < scores[opponent][fencer]) {
                    losses++;
                }
            }
            rows.add(new AggregateRow(names[fencer], matches, victories,
                    given, received, wins, losses));
        }
        return rows;
    }

    public record AggregateRow(
            String name,
            int matches,
            int victories,
            int given,
            int received,
            int wins,
            int losses) {}

    public record RankingRow(
            int position,
            String name,
            int victories,
            int given,
            int received,
            int index,
            int percent) {}
}
