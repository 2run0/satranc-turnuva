package com.zug.service;

import com.zug.exception.BusinessRuleException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class SwissPairingService {

    private static final int BACKTRACK_NODE_LIMIT = 50_000;

    public record PairedMatch(PlayerStats beyaz, PlayerStats siyah) {
    }

    public record PairingResult(List<PairedMatch> matches, PlayerStats byePlayer) {
    }

    public PairingResult generatePairings(int nextRoundNo, List<PlayerStats> activePlayers) {
        if (activePlayers == null || activePlayers.size() < 2) {
            throw new BusinessRuleException("Yeni tur baslatmak icin en az 2 aktif oyuncu gereklidir.");
        }

        List<PlayerStats> sorted = new ArrayList<>(activePlayers);
        if (nextRoundNo == 1) {
            sorted.sort(Comparator
                    .comparingInt(PlayerStats::baslangicElo).reversed()
                    .thenComparing(PlayerStats::kullaniciId));
        } else {
            sorted.sort(Comparator
                    .comparingDouble(PlayerStats::puan).reversed()
                    .thenComparing(Comparator.comparingDouble(PlayerStats::buchholz).reversed())
                    .thenComparing(Comparator.comparingInt(PlayerStats::baslangicElo).reversed())
                    .thenComparing(PlayerStats::kullaniciId));
        }

        PlayerStats byePlayer = null;
        if (sorted.size() % 2 == 1) {
            int byeIndex = selectByeIndex(sorted);
            byePlayer = sorted.remove(byeIndex);
        }

        List<PairedMatch> pairedMatches;
        if (nextRoundNo == 1) {
            pairedMatches = pairRoundOne(sorted);
        } else {
            pairedMatches = pairSubsequentRound(sorted);
        }

        // En ust sirali mac 1. masaya gelecek sekilde onceliklendir
        pairedMatches.sort(Comparator
                .comparingDouble((PairedMatch m) -> m.beyaz().puan() + m.siyah().puan()).reversed()
                .thenComparing(Comparator.comparingDouble(
                        (PairedMatch m) -> Math.max(m.beyaz().puan(), m.siyah().puan())
                ).reversed())
                .thenComparing(Comparator.comparingInt(
                        (PairedMatch m) -> m.beyaz().baslangicElo() + m.siyah().baslangicElo()
                ).reversed())
                .thenComparing(Comparator.comparingInt(
                        (PairedMatch m) -> Math.max(m.beyaz().baslangicElo(), m.siyah().baslangicElo())
                ).reversed()));

        return new PairingResult(pairedMatches, byePlayer);
    }

    private int selectByeIndex(List<PlayerStats> sorted) {
        for (int i = sorted.size() - 1; i >= 0; i--) {
            if (!sorted.get(i).hasReceivedBye()) {
                return i;
            }
        }
        return sorted.size() - 1;
    }

    private List<PairedMatch> pairRoundOne(List<PlayerStats> sorted) {
        int half = sorted.size() / 2;
        List<PairedMatch> matches = new ArrayList<>(half);
        for (int i = 0; i < half; i++) {
            PlayerStats top = sorted.get(i);
            PlayerStats bottom = sorted.get(i + half);
            if (i % 2 == 0) {
                matches.add(new PairedMatch(top, bottom));
            } else {
                matches.add(new PairedMatch(bottom, top));
            }
        }
        return matches;
    }

    private List<PairedMatch> pairSubsequentRound(List<PlayerStats> pool) {
        List<PairedMatch> result = new ArrayList<>(pool.size() / 2);
        boolean[] used = new boolean[pool.size()];

        // 1. Asama: Tekrar mac yasagi + uclu ayni renk yasagi
        int[] budget = new int[]{BACKTRACK_NODE_LIMIT};
        if (backtrack(pool, used, pool.size(), true, result, budget)) {
            return result;
        }

        // 2. Asama: Uclu renk kisitini esnet, tekrar mac yasagini koru
        result.clear();
        used = new boolean[pool.size()];
        budget[0] = BACKTRACK_NODE_LIMIT;
        if (backtrack(pool, used, pool.size(), false, result, budget)) {
            return result;
        }

        // 3. Asama (matematiken tekrarsiz eslesme mumkun olmayan cok ileri turlar icin):
        // en yakin puanli eslestirme
        return fallbackGreedyPairing(pool);
    }

    private boolean backtrack(
            List<PlayerStats> pool,
            boolean[] used,
            int remaining,
            boolean enforceStrictColor,
            List<PairedMatch> result,
            int[] nodeBudget
    ) {
        if (remaining == 0) {
            return true;
        }
        if (nodeBudget[0] <= 0) {
            return false;
        }
        nodeBudget[0]--;

        int firstIdx = -1;
        for (int i = 0; i < pool.size(); i++) {
            if (!used[i]) {
                firstIdx = i;
                break;
            }
        }
        if (firstIdx == -1) {
            return true;
        }

        PlayerStats first = pool.get(firstIdx);
        List<Integer> candidates = buildOrderedCandidates(pool, used, firstIdx, enforceStrictColor);

        used[firstIdx] = true;
        for (int candIdx : candidates) {
            used[candIdx] = true;
            PairedMatch match = assignColors(first, pool.get(candIdx), result.size());
            result.add(match);

            if (backtrack(pool, used, remaining - 2, enforceStrictColor, result, nodeBudget)) {
                return true;
            }

            result.remove(result.size() - 1);
            used[candIdx] = false;
        }
        used[firstIdx] = false;
        return false;
    }

    private List<Integer> buildOrderedCandidates(
            List<PlayerStats> pool,
            boolean[] used,
            int firstIdx,
            boolean enforceStrictColor
    ) {
        PlayerStats first = pool.get(firstIdx);

        // Ayni puan grubundaki kalan oyuncularin goreli indekslerini hesapla (ust yari vs alt yari)
        List<Integer> sameScoreIndices = new ArrayList<>();
        for (int i = firstIdx; i < pool.size(); i++) {
            if (!used[i] && Double.compare(pool.get(i).puan(), first.puan()) == 0) {
                sameScoreIndices.add(i);
            }
        }
        int idealSameScoreOffset = Math.max(1, sameScoreIndices.size() / 2);

        List<CandidateOption> options = new ArrayList<>();
        for (int j = firstIdx + 1; j < pool.size(); j++) {
            if (used[j]) {
                continue;
            }
            PlayerStats cand = pool.get(j);
            if (first.hasPlayedAgainst(cand)) {
                continue;
            }
            if (enforceStrictColor && hasTripleColorConflict(first, cand)) {
                continue;
            }

            double scoreDiff = Math.abs(first.puan() - cand.puan());
            int colorPenalty = computeColorPenalty(first, cand);
            int halfSplitDistance;
            if (scoreDiff == 0.0) {
                int relPos = sameScoreIndices.indexOf(j);
                halfSplitDistance = Math.abs(relPos - idealSameScoreOffset);
            } else {
                halfSplitDistance = j - firstIdx;
            }

            options.add(new CandidateOption(j, scoreDiff, colorPenalty, halfSplitDistance));
        }

        options.sort(Comparator
                .comparingDouble(CandidateOption::scoreDiff)
                .thenComparingInt(CandidateOption::colorPenalty)
                .thenComparingInt(CandidateOption::halfSplitDistance)
                .thenComparingInt(CandidateOption::index));

        List<Integer> ordered = new ArrayList<>(options.size());
        for (CandidateOption opt : options) {
            ordered.add(opt.index());
        }
        return ordered;
    }

    private boolean hasTripleColorConflict(PlayerStats a, PlayerStats b) {
        Character forcedA = a.forcedColor();
        Character forcedB = b.forcedColor();
        return forcedA != null && forcedA.equals(forcedB);
    }

    private int computeColorPenalty(PlayerStats a, PlayerStats b) {
        if (hasTripleColorConflict(a, b)) {
            return 3;
        }
        int balA = a.colorBalance();
        int balB = b.colorBalance();
        // Zit renk ihtiyaci varsa en ideal eslesme (0)
        if ((balA > 0 && balB < 0) || (balA < 0 && balB > 0)) {
            return 0;
        }
        // Birinin rengi dengedeyse (0) yine iyi (1)
        if (balA == 0 || balB == 0) {
            return 1;
        }
        // Ikisi de ayni yonde renk dengesizligine sahipse ceza (2)
        return 2;
    }

    private PairedMatch assignColors(PlayerStats a, PlayerStats b, int matchIndex) {
        Character forcedA = a.forcedColor();
        Character forcedB = b.forcedColor();

        if (Character.valueOf('W').equals(forcedA) && !Character.valueOf('W').equals(forcedB)) {
            return new PairedMatch(a, b);
        }
        if (Character.valueOf('W').equals(forcedB) && !Character.valueOf('W').equals(forcedA)) {
            return new PairedMatch(b, a);
        }
        if (Character.valueOf('B').equals(forcedA) && !Character.valueOf('B').equals(forcedB)) {
            return new PairedMatch(b, a);
        }
        if (Character.valueOf('B').equals(forcedB) && !Character.valueOf('B').equals(forcedA)) {
            return new PairedMatch(a, b);
        }

        int balA = a.colorBalance();
        int balB = b.colorBalance();
        if (balA < balB) {
            return new PairedMatch(a, b);
        }
        if (balB < balA) {
            return new PairedMatch(b, a);
        }

        Character lastA = a.lastColor();
        Character lastB = b.lastColor();
        if (Character.valueOf('B').equals(lastA) && Character.valueOf('W').equals(lastB)) {
            return new PairedMatch(a, b);
        }
        if (Character.valueOf('B').equals(lastB) && Character.valueOf('W').equals(lastA)) {
            return new PairedMatch(b, a);
        }

        return (matchIndex % 2 == 0) ? new PairedMatch(a, b) : new PairedMatch(b, a);
    }

    private List<PairedMatch> fallbackGreedyPairing(List<PlayerStats> pool) {
        List<PairedMatch> matches = new ArrayList<>(pool.size() / 2);
        boolean[] used = new boolean[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            if (used[i]) {
                continue;
            }
            used[i] = true;
            for (int j = i + 1; j < pool.size(); j++) {
                if (!used[j]) {
                    used[j] = true;
                    matches.add(assignColors(pool.get(i), pool.get(j), matches.size()));
                    break;
                }
            }
        }
        return matches;
    }

    private record CandidateOption(int index, double scoreDiff, int colorPenalty, int halfSplitDistance) {
    }
}
