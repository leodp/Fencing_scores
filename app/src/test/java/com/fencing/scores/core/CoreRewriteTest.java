package com.fencing.scores.core;

import com.fencing.scores.core.io.MergedCsvCodec;
import com.fencing.scores.core.io.KoCsvCodec;
import com.fencing.scores.core.io.QrPayloadCodec;
import com.fencing.scores.core.io.RoundCsvCodec;
import com.fencing.scores.core.merged.MergedTable;
import com.fencing.scores.core.ko.EmptyAutoAdvance;
import com.fencing.scores.core.ko.KoMatch;
import com.fencing.scores.core.ko.KoReference;
import com.fencing.scores.core.ko.KoRanking;
import com.fencing.scores.core.merged.MergedRanking;
import com.fencing.scores.core.merged.MergedRow;
import com.fencing.scores.core.model.RoundMatrix;
import com.fencing.scores.core.rounds.RoundRanking;
import com.fencing.scores.core.rounds.RoundStats;
import com.fencing.scores.core.session.KoBackupContract;
import com.fencing.scores.core.session.SessionContract;

import org.junit.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CoreRewriteTest {
    @Test
    public void standardKoRankingUsesProgressLostAndThirdPlaceRules() {
        KoMatch finalMatch = new KoMatch(1, 0, "Alice", "Bob");
        finalMatch.score1 = 15;
        finalMatch.score2 = 10;
        finalMatch.winner = "Alice";
        KoMatch semi1 = new KoMatch(0, 0, "Alice", "Carol");
        semi1.score1 = 15;
        semi1.score2 = 5;
        semi1.winner = "Alice";
        KoMatch semi2 = new KoMatch(0, 1, "Bob", "Carol");
        semi2.score1 = 15;
        semi2.score2 = 5;
        semi2.winner = "Bob";
        java.util.List<java.util.List<KoMatch>> rounds = Arrays.asList(
            Arrays.asList(semi1, semi2),
            Arrays.asList(finalMatch));
        java.util.Map<String, Integer> finalPositions =
            new java.util.HashMap<>();
        finalPositions.put("Alice", 1);
        finalPositions.put("Bob", 2);
        finalPositions.put("Carol", 3);
        java.util.List<String> ranked = KoRanking.rankStandard(
            Arrays.asList("Alice", "Bob", "Carol"),
            rounds,
            finalPositions,
            "Carol",
            null,
            name -> name);
        assertEquals("Alice", ranked.get(0));
        assertEquals("Bob", ranked.get(1));
        assertEquals("Carol", ranked.get(2));
    }

    @Test
    public void roundMatrixUsesFightAgainstSemanticsAndDefensiveCopy() {
        int[][] scores = {{-1, 5}, {2, -1}};
        RoundMatrix matrix = new RoundMatrix(scores);
        scores[0][1] = 99;
        assertEquals(5, matrix.get(0, 1));
        assertEquals(-1, matrix.get(0, 0));
        assertEquals(2, matrix.get(1, 0));
    }

    @Test
    public void roundAndMergedCsvCodecsPreserveTheirHeadersAndRows() {
        String roundHeader = RoundCsvCodec.roundBackupHeader(5);
        assertEquals("Nr,Name,1,2,3,4,5,V,→,←,I,%,P", roundHeader);
        String roundCsv = roundHeader + "\n1,Alice,5,2,1,0,0,1,5,2,3,100,1\n"
            + "2,Bob,2,5,0,0,0,0,2,5,-3,0,2\n";
        java.util.List<RoundCsvCodec.RoundRow> roundRows =
            RoundCsvCodec.parse(roundCsv);
        assertEquals(2, roundRows.size());
        assertEquals("Alice", roundRows.get(0).name);
        assertEquals(5, roundRows.get(0).scores[0]);

        MergedRow merged = new MergedRow(
            1, "Alice", 2, 1, 7, 4, 3, 50, 2, "B", 4);
        String mergedCsv = MergedCsvCodec.encode(java.util.Arrays.asList(merged));
        java.util.List<MergedRow> parsed = MergedCsvCodec.parse(mergedCsv);
        assertEquals(1, parsed.size());
        assertEquals("Alice", parsed.get(0).name);
        assertEquals("B", parsed.get(0).group);
        assertEquals(Integer.valueOf(4), parsed.get(0).finalPos);
        assertEquals(7, parsed.get(0).given);
        assertEquals(4, parsed.get(0).received);
    }

    @Test
    public void sessionContractAndRoundCsvHeaderRemainStable() {
        assertEquals("Fencing_backup.csv",
            SessionContract.roundBackupFilename(1));
        assertEquals("Fencing_backup_R3.csv",
            SessionContract.roundBackupFilename(3));
        assertTrue(SessionContract.shouldWriteBackup(false));
        assertFalse(SessionContract.shouldWriteBackup(true));
        assertTrue(SessionContract.allBackupFilenames(3).contains("Merged_backup.csv"));
        assertTrue(SessionContract.allBackupFilenames(3).contains("KO_backup.csv"));

        assertEquals("Nr,Name,1,2,V,→,←,I,%,P",
            RoundCsvCodec.roundBackupHeader(2));
        assertTrue(RoundCsvCodec.isValidParticipantCount(128));
        assertFalse(RoundCsvCodec.isValidParticipantCount(129));
    }

    @Test
    public void koCsvMatchRowsPreserveTreeRoundAndOptionalScores() {
        java.util.List<String> lines = Arrays.asList(
            "Tree,Round,Match,Participant1,Score1,Participant2,Score2,Winner",
            "G1,1,2,Alice,,Bob,,Alice",
            "#META,8,false,5");
        java.util.List<KoCsvCodec.MatchRow> rows =
            KoCsvCodec.parseMatchRows(lines);
        assertEquals(1, rows.size());
        KoCsvCodec.MatchRow row = rows.get(0);
        assertEquals("G1", row.treeId);
        assertEquals(1, row.roundIndex);
        assertEquals(2, row.matchIndex);
        assertEquals("Alice", row.participant1);
        assertEquals(null, row.score1);
        assertEquals("Alice", row.winner);
        assertEquals("G1,1,2,Alice,,Bob,,Alice",
            KoCsvCodec.encodeMatchRow(row));
    }

    @Test
    public void koBackupMetadataAndRankingRemainCompatible() {
        java.util.List<String> backup = Arrays.asList(
            "#META,16,true,6",
            "#ROSTER,unused",
            "#GROUP,G1,1,4,Mix P=1,unused");
        KoBackupContract.Metadata metadata =
            KoBackupContract.parseMetadata(backup);
        assertTrue(metadata.foundMeta);
        assertEquals(16, metadata.koSize);
        assertTrue(metadata.repechage);
        assertEquals(6, metadata.mode);

        java.util.List<String> names = Arrays.asList("Alice", "Bob", "Carol");
        java.util.Map<String, Integer> progress = new java.util.HashMap<>();
        progress.put("Alice", 5);
        progress.put("Bob", 3);
        progress.put("Carol", 3);
        java.util.Map<String, Integer> finalPositions = new java.util.HashMap<>();
        finalPositions.put("Alice", 1);
        finalPositions.put("Bob", 2);
        finalPositions.put("Carol", 3);
        assertEquals(Arrays.asList("Alice", "Bob", "Carol"),
            KoRanking.rankParticipants(names, progress, finalPositions));
    }

    @Test
    public void koReferencesAndEmptyByesBehaveDeterministically() {
        String[] names = {"Alice", "Empty", "Carol"};
        assertEquals("Alice", KoReference.resolveParticipant(names, names.length, "1"));
        assertEquals("Empty", KoReference.resolveParticipant(names, names.length, "2"));
        assertTrue(KoReference.isWinnerReference("W1"));
        assertTrue(KoReference.isLoserReference("L1"));

        java.util.List<KoMatch> first = Arrays.asList(
            new KoMatch(0, 0, "1", "2"),
            new KoMatch(0, 1, "3", "4"));
        java.util.List<KoMatch> second = Arrays.asList(
            new KoMatch(1, 0, "W1", "W2"));
        assertTrue(EmptyAutoAdvance.applyRound1(first, second, names));
        assertEquals("Alice", first.get(0).winner);
        assertEquals("Carol", first.get(1).winner);
    }

    @Test
    public void koAllRoundsAutoAdvanceKeepsCoreAndUiCompatible() {
        String[] names = {"Alice", "Empty", "Carol"};
        java.util.List<KoMatch> round1 = Arrays.asList(
            new KoMatch(0, 0, "1", "2"));
        java.util.List<KoMatch> round2 = Arrays.asList(
            new KoMatch(1, 0, "W1", "Empty"));
        java.util.List<java.util.List<KoMatch>> rounds =
            Arrays.asList(round1, round2);
        assertTrue(EmptyAutoAdvance.applyAllRounds(rounds, names));
        assertEquals("Alice", round1.get(0).winner);
        assertEquals("Alice", round2.get(0).winner);
        assertEquals(15, round2.get(0).score1);
    }

    @Test
    public void roundRankingUsesPercentIndexGivenAndReceived() {
        String[] names = {"Alice", "Bob", "Carol"};
        int[][] scores = {
            {-1, 5, 5},
            {2, -1, 2},
            {2, 5, -1}
        };
        RoundMatrix matrix = new RoundMatrix(scores);
        List<RoundStats> sorted = RoundRanking.sort(RoundRanking.stats(names, matrix));

        assertEquals(3, sorted.size());
        assertEquals("Round ranking should preserve descending performance order",
            0, sorted.get(0).index);
    }

    @Test
    public void roundRankingMarksCompleteTiesWithSharedPositions() {
        RoundStats a = new RoundStats(0, 1, 1, 1, 5, 5);
        RoundStats b = new RoundStats(1, 1, 1, 1, 5, 5);
        int[] positions = RoundRanking.sharedPositions(Arrays.asList(a, b));
        assertEquals(1, positions[0]);
        assertEquals(1, positions[1]);
    }

    @Test
    public void finalPositionsKeepTieKeysAndProduceUniquePositions() {
        MergedRanking.Standing a = new MergedRanking.Standing(0, 100, 3, 5, 2);
        MergedRanking.Standing b = new MergedRanking.Standing(1, 100, 3, 5, 2);
        int[] positions = MergedRanking.finalPositions(Arrays.asList(a, b), new Random(1));
        assertTrue(positions[0] == 1 || positions[0] == 2);
        assertTrue(positions[1] == 1 || positions[1] == 2);
        assertFalse(positions[0] == positions[1]);
    }

    @Test
    public void qrAndMergedCsvCodecsRemainIndependentOfAndroid() throws IOException {
        String payload = QrPayloadCodec.encode("Nr,Name\n1,Alice\n");
        assertFalse(payload.isEmpty());
        assertEquals("Nr,Name\n1,Alice\n", QrPayloadCodec.decode(payload));

        MergedRow row = new MergedRow(1, "Alice", 1, 1, 5, 2, 3, 100, 2, "B", 4);
        String csv = MergedCsvCodec.encode(Arrays.asList(row));
        assertTrue(csv.startsWith(MergedCsvCodec.HEADER));
        assertTrue(csv.contains("Alice"));
        assertTrue(csv.contains(",B,4"));
    }

    @Test
    public void koBackupContractPreservesMetadataNames() {
        assertEquals("#META,8,true,5",
            KoBackupContract.metaLine(8, true, 5));
        String packed = KoBackupContract.packNames(new String[]{"Alice", "Bob"});
        assertFalse(packed.isEmpty());
        assertTrue(java.util.Arrays.equals(
            new String[]{"Alice", "B\\ob", "Jérôme"},
            KoBackupContract.unpackNames(KoBackupContract.packNames(
                new String[]{"Alice", "B\\ob", "Jérôme"}))));
    }
}
