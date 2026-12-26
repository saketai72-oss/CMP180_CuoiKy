package chess.server.storage;

import chess.common.chess.GameResult;
import chess.common.chess.PieceColor;
import chess.common.rmi.MatchRecord;
import chess.common.rmi.PlayerStats;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Persistent file storage for rankings and match history using java.io buffered streams (CMP180 Ch. 2).
 */
public class MatchStorage {
    private static final int INITIAL_ELO = 1200;
    private static final int ELO_K_FACTOR = 32;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final File dataDir;
    private final File rankingsFile;
    private final File historyFile;
    private final File matchesDir;

    private final Map<String, MutableStats> statsMap = new HashMap<>();
    private final List<MatchRecord> matchHistory = new ArrayList<>();

    public MatchStorage(File dataDir) {
        this.dataDir = dataDir;
        this.rankingsFile = new File(dataDir, "rankings.csv");
        this.historyFile = new File(dataDir, "matches_index.csv");
        this.matchesDir = new File(dataDir, "matches");
        if (!dataDir.exists()) dataDir.mkdirs();
        if (!matchesDir.exists()) matchesDir.mkdirs();
        load();
    }

    public synchronized void ensurePlayer(String username) {
        if (username == null || username.isBlank()) return;
        if (!statsMap.containsKey(username)) {
            statsMap.put(username, new MutableStats(username, INITIAL_ELO, 0, 0, 0));
            saveRankings();
        }
    }

    public synchronized MatchRecord recordMatch(String whitePlayer, String blackPlayer,
                                                GameResult result, int moveCount, String pgn) {
        if (result == null || !result.isGameOver()) return null;
        MutableStats w = statsMap.computeIfAbsent(whitePlayer, u -> new MutableStats(u, INITIAL_ELO, 0, 0, 0));
        MutableStats b = statsMap.computeIfAbsent(blackPlayer, u -> new MutableStats(u, INITIAL_ELO, 0, 0, 0));

        double expectedWhite = 1.0 / (1.0 + Math.pow(10.0, (b.elo - w.elo) / 400.0));
        double scoreWhite;
        if (result.isDraw()) {
            scoreWhite = 0.5;
            w.draws++;
            b.draws++;
        } else if (result.getWinner() == PieceColor.WHITE) {
            scoreWhite = 1.0;
            w.wins++;
            b.losses++;
        } else {
            scoreWhite = 0.0;
            w.losses++;
            b.wins++;
        }

        int delta = (int) Math.round(ELO_K_FACTOR * (scoreWhite - expectedWhite));
        w.elo = Math.max(100, w.elo + delta);
        b.elo = Math.max(100, b.elo - delta);

        String matchId = "M" + System.currentTimeMillis();
        String playedAt = LocalDateTime.now().format(TIME_FMT);
        MatchRecord record = new MatchRecord(matchId, whitePlayer, blackPlayer, result, moveCount, playedAt, pgn);
        matchHistory.add(0, record);
        if (matchHistory.size() > 100) {
            matchHistory.remove(matchHistory.size() - 1);
        }

        saveRankings();
        saveMatchFile(record);
        saveHistoryIndex();
        return record;
    }

    public synchronized List<PlayerStats> getLeaderboard() {
        List<PlayerStats> list = new ArrayList<>();
        for (MutableStats m : statsMap.values()) {
            list.add(m.toImmutable());
        }
        list.sort(Comparator.comparingInt(PlayerStats::getElo).reversed()
                .thenComparing(Comparator.comparingInt(PlayerStats::getWins).reversed())
                .thenComparing(PlayerStats::getUsername));
        return list;
    }

    public synchronized PlayerStats getPlayerStats(String username) {
        MutableStats m = statsMap.get(username);
        return m != null ? m.toImmutable() : new PlayerStats(username, INITIAL_ELO, 0, 0, 0);
    }

    public synchronized List<MatchRecord> getRecentMatches(String usernameFilter) {
        List<MatchRecord> out = new ArrayList<>();
        String filter = usernameFilter == null ? "" : usernameFilter.trim();
        for (MatchRecord r : matchHistory) {
            if (filter.isEmpty()
                    || r.getWhitePlayer().equalsIgnoreCase(filter)
                    || r.getBlackPlayer().equalsIgnoreCase(filter)) {
                out.add(r);
            }
        }
        return out;
    }

    private void load() {
        if (rankingsFile.exists()) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(rankingsFile), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("username,")) continue;
                    String[] parts = line.split(",", -1);
                    if (parts.length >= 5) {
                        String u = parts[0];
                        statsMap.put(u, new MutableStats(
                                u, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                                Integer.parseInt(parts[3]), Integer.parseInt(parts[4])));
                    }
                }
            } catch (Exception e) {
                System.err.println("[MatchStorage] Failed loading rankings: " + e.getMessage());
            }
        }

        if (historyFile.exists()) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(historyFile), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("matchId|")) continue;
                    String[] parts = line.split("\\|", -1);
                    if (parts.length >= 6) {
                        String id = parts[0];
                        String pgn = readPgnFile(id);
                        matchHistory.add(new MatchRecord(
                                id, parts[1], parts[2], GameResult.valueOf(parts[3]),
                                Integer.parseInt(parts[4]), parts[5], pgn));
                    }
                }
            } catch (Exception e) {
                System.err.println("[MatchStorage] Failed loading match history: " + e.getMessage());
            }
        }
    }

    private void saveRankings() {
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(rankingsFile), StandardCharsets.UTF_8))) {
            bw.write("username,elo,wins,draws,losses");
            bw.newLine();
            for (MutableStats m : statsMap.values()) {
                bw.write(sanitize(m.username) + "," + m.elo + "," + m.wins + "," + m.draws + "," + m.losses);
                bw.newLine();
            }
            bw.flush();
        } catch (IOException e) {
            System.err.println("[MatchStorage] Failed saving rankings: " + e.getMessage());
        }
    }

    private void saveHistoryIndex() {
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(historyFile), StandardCharsets.UTF_8))) {
            bw.write("matchId|white|black|result|moves|playedAt");
            bw.newLine();
            for (MatchRecord r : matchHistory) {
                bw.write(r.getMatchId() + "|" + sanitize(r.getWhitePlayer()) + "|"
                        + sanitize(r.getBlackPlayer()) + "|" + r.getResult().name() + "|"
                        + r.getMoveCount() + "|" + r.getPlayedAt());
                bw.newLine();
            }
            bw.flush();
        } catch (IOException e) {
            System.err.println("[MatchStorage] Failed saving history index: " + e.getMessage());
        }
    }

    private void saveMatchFile(MatchRecord record) {
        File pgnFile = new File(matchesDir, record.getMatchId() + ".pgn");
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(pgnFile), StandardCharsets.UTF_8))) {
            bw.write(record.getPgn() != null ? record.getPgn() : "");
            bw.flush();
        } catch (IOException e) {
            System.err.println("[MatchStorage] Failed saving PGN: " + e.getMessage());
        }
    }

    private String readPgnFile(String matchId) {
        File pgnFile = new File(matchesDir, matchId + ".pgn");
        if (!pgnFile.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(pgnFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException ignored) {
        }
        return sb.toString();
    }

    private static String sanitize(String s) {
        return s == null ? "" : s.replace(",", "_").replace("|", "_").trim();
    }

    private static final class MutableStats {
        final String username;
        int elo;
        int wins;
        int draws;
        int losses;

        MutableStats(String username, int elo, int wins, int draws, int losses) {
            this.username = username;
            this.elo = elo;
            this.wins = wins;
            this.draws = draws;
            this.losses = losses;
        }

        PlayerStats toImmutable() {
            return new PlayerStats(username, elo, wins, draws, losses);
        }
    }
}
