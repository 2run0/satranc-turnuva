package com.zug.service;

import com.zug.dto.BracketMatchResponse;
import com.zug.dto.BracketResponse;
import com.zug.dto.BracketRoundResponse;
import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.Masa;
import com.zug.entity.SalonBolgesi;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
import com.zug.exception.ResourceNotFoundException;
import com.zug.repository.MacRepository;
import com.zug.repository.MasaRepository;
import com.zug.repository.TurRepository;
import com.zug.repository.TurnuvaKatilimciRepository;
import com.zug.repository.TurnuvaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KnockoutBracketService {

    private static final String KNOCKOUT_TYPE = "ELEME";
    private static final String TOURNAMENT_READY = "HAZIRLIK";
    private static final String TOURNAMENT_LIVE = "DEVAM";

    private static final String ROUND_WAITING = "BEKLEMEDE";
    private static final String ROUND_LIVE = "OYNANIYOR";
    private static final String ROUND_DONE = "TAMAMLANDI";

    private static final String MATCH_PENDING = "BEKLEMEDE";
    private static final String MATCH_APPROVED = "ONAYLANDI";

    private static final String COLOR_WHITE = "BEYAZ";
    private static final String COLOR_BLACK = "SIYAH";

    private static final String BOARD_OCCUPIED = "DOLU";

    private final TurnuvaRepository turnuvaRepository;
    private final TurnuvaKatilimciRepository katilimciRepository;
    private final TurRepository turRepository;
    private final MacRepository macRepository;
    private final MasaRepository masaRepository;
    private final BoardAllocationService boardAllocationService;

    @Transactional
    public BracketResponse generateBracket(Integer turnuvaId) {
        Turnuva turnuva = turnuvaRepository.findById(turnuvaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId));

        if (!KNOCKOUT_TYPE.equals(turnuva.getTurnuvaTipi())) {
            throw new BusinessRuleException(
                    "Eleme agaci yalnizca ELEME tipindeki turnuvalarda olusturulabilir (mevcut: "
                            + turnuva.getTurnuvaTipi() + ")."
            );
        }

        if (!TOURNAMENT_READY.equals(turnuva.getDurum()) || turRepository.countByTurnuvaTurnuvaId(turnuvaId) > 0) {
            throw new ConflictException(
                    "Eleme agaci yalnizca HAZIRLIK durumundaki ve henuz turu uretilmemis turnuvalar icin olusturulabilir."
            );
        }

        List<TurnuvaKatilimci> activeParticipants = katilimciRepository.findByTurnuvaIdWithKullanici(turnuvaId).stream()
                .filter(tk -> Boolean.TRUE.equals(tk.getAktif()))
                .sorted(Comparator
                        .comparingInt(this::effectiveSeedElo).reversed()
                        .thenComparing(tk -> tk.getKullanici().getKullaniciId()))
                .toList();

        int playerCount = activeParticipants.size();
        if (playerCount < 2) {
            throw new BusinessRuleException("Eleme agaci olusturmak icin en az 2 aktif katilimci gereklidir.");
        }

        int totalRounds = 1;
        int bracketSize = 2;
        while (bracketSize < playerCount) {
            bracketSize *= 2;
            totalRounds++;
        }

        List<Integer> seedOrder = buildSeedOrder(bracketSize);
        int round1MatchCount = bracketSize / 2;

        // 1. turda gercekten oynanacak mac sayisini (BAY haric) hesapla ve musait masalari ayir
        int realRound1MatchCount = 0;
        for (int i = 0; i < round1MatchCount; i++) {
            int seedB = seedOrder.get(2 * i + 1);
            if (seedB <= playerCount) {
                realRound1MatchCount++;
            }
        }

        List<Masa> allocatedBoards = List.of();
        if (realRound1MatchCount > 0) {
            List<Masa> availableBoards = masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc();
            allocatedBoards = boardAllocationService.allocateBoards(realRound1MatchCount, availableBoards);
        }

        turnuva.setToplamTurSayisi(totalRounds);
        turnuva.setDurum(TOURNAMENT_LIVE);
        turnuvaRepository.save(turnuva);

        // Tum turlari (1..k) olustur
        LocalDateTime now = LocalDateTime.now();
        boolean round1AllByes = (realRound1MatchCount == 0);
        List<Tur> roundsToSave = new ArrayList<>(totalRounds);
        for (int turNo = 1; turNo <= totalRounds; turNo++) {
            String turDurum;
            LocalDateTime baslangicTar = null;
            if (turNo == 1) {
                turDurum = round1AllByes ? ROUND_DONE : ROUND_LIVE;
                baslangicTar = now;
            } else if (turNo == 2 && round1AllByes) {
                turDurum = ROUND_LIVE;
                baslangicTar = now;
            } else {
                turDurum = ROUND_WAITING;
            }

            roundsToSave.add(Tur.builder()
                    .turnuva(turnuva)
                    .turNo(turNo)
                    .baslangicTar(baslangicTar)
                    .durum(turDurum)
                    .build());
        }

        List<Tur> savedRounds = turRepository.saveAllAndFlush(roundsToSave);
        Map<Integer, Tur> roundsByNo = savedRounds.stream()
                .collect(Collectors.toMap(Tur::getTurNo, t -> t));

        // 01_schema.sql trg_kontrol_mac_kurallari geregi sonraki_mac_id mevcut ve daha ileri bir turda olmalidir.
        // Bu nedenle mac dugumleri yukaridan asagiya (Final -> ... -> Tur 1) kaydedilir.
        Map<Integer, List<Mac>> savedMatchesByRound = new HashMap<>();

        for (int turNo = totalRounds; turNo >= 2; turNo--) {
            int matchCount = bracketSize / (1 << turNo);
            Tur currentRound = roundsByNo.get(turNo);
            List<Mac> parentRoundMatches = (turNo == totalRounds) ? null : savedMatchesByRound.get(turNo + 1);

            List<Mac> roundMatches = new ArrayList<>(matchCount);
            for (int i = 0; i < matchCount; i++) {
                Mac parentMatch = (parentRoundMatches != null) ? parentRoundMatches.get(i / 2) : null;
                String parentColor = (parentMatch != null) ? ((i % 2 == 0) ? COLOR_WHITE : COLOR_BLACK) : null;

                roundMatches.add(Mac.builder()
                        .tur(currentRound)
                        .masa(null)
                        .beyazOyuncu(null)
                        .siyahOyuncu(null)
                        .sonuc(null)
                        .onayDurumu(MATCH_PENDING)
                        .sonrakiMac(parentMatch)
                        .sonrakiMacRengi(parentColor)
                        .build());
            }

            savedMatchesByRound.put(turNo, macRepository.saveAllAndFlush(roundMatches));
        }

        // 1. Tur maclarini (gercek maclar + BAY maclari) olustur
        Tur round1 = roundsByNo.get(1);
        List<Mac> round2Matches = (totalRounds >= 2) ? savedMatchesByRound.get(2) : null;
        List<Mac> round1MatchesToSave = new ArrayList<>(round1MatchCount);

        int boardCursor = 0;
        for (int i = 0; i < round1MatchCount; i++) {
            int seedA = seedOrder.get(2 * i);
            int seedB = seedOrder.get(2 * i + 1);

            Kullanici playerA = activeParticipants.get(seedA - 1).getKullanici();
            Kullanici playerB = (seedB <= playerCount)
                    ? activeParticipants.get(seedB - 1).getKullanici()
                    : null;

            Mac parentMatch = (round2Matches != null) ? round2Matches.get(i / 2) : null;
            String parentColor = (parentMatch != null) ? ((i % 2 == 0) ? COLOR_WHITE : COLOR_BLACK) : null;

            if (playerB == null) {
                // BAY maci: siyahOyuncu = null, masa = null, sonuc = "1-0", onayDurumu = "ONAYLANDI"
                round1MatchesToSave.add(Mac.builder()
                        .tur(round1)
                        .masa(null)
                        .beyazOyuncu(playerA)
                        .siyahOyuncu(null)
                        .sonuc("1-0")
                        .onayDurumu(MATCH_APPROVED)
                        .sonrakiMac(parentMatch)
                        .sonrakiMacRengi(parentColor)
                        .build());
            } else {
                Masa board = allocatedBoards.get(boardCursor++);
                round1MatchesToSave.add(Mac.builder()
                        .tur(round1)
                        .masa(board)
                        .beyazOyuncu(playerA)
                        .siyahOyuncu(playerB)
                        .sonuc(null)
                        .onayDurumu(MATCH_PENDING)
                        .sonrakiMac(parentMatch)
                        .sonrakiMacRengi(parentColor)
                        .build());
            }
        }

        // Trigger uyumu: Maclar once MUSAIT masalarla ve bos 2. tur slotlariyla saveAllAndFlush edilir.
        // PostgreSQL'de trg_mac_sonrasi_otomasyon masalari DOLU yapar ve BAY kazananlarini 2. tura yazar.
        List<Mac> savedRound1 = macRepository.saveAllAndFlush(round1MatchesToSave);
        savedMatchesByRound.put(1, savedRound1);

        // Bellek/JPA baglamini (ve birim testlerini) senkronize et: atanan masalari DOLU yap
        if (!allocatedBoards.isEmpty()) {
            for (Masa board : allocatedBoards) {
                board.setDurum(BOARD_OCCUPIED);
            }
            masaRepository.saveAll(allocatedBoards);
        }

        // 1. tur BAY kazananlarini 2. turdaki sonrakiMac slotuna bellek/JPA uzerinde senkronize et
        // (2. tur macinin onay_durumu ve sonuc alanlari degismedigi icin DB trigger'i ile cakisMA Olmaz)
        Set<Mac> updatedRound2Matches = new LinkedHashSet<>();
        for (Mac r1Match : savedRound1) {
            if (r1Match.getSiyahOyuncu() == null
                    && MATCH_APPROVED.equals(r1Match.getOnayDurumu())
                    && r1Match.getSonrakiMac() != null) {
                Mac nextMatch = r1Match.getSonrakiMac();
                if (COLOR_WHITE.equals(r1Match.getSonrakiMacRengi())) {
                    nextMatch.setBeyazOyuncu(r1Match.getBeyazOyuncu());
                } else if (COLOR_BLACK.equals(r1Match.getSonrakiMacRengi())) {
                    nextMatch.setSiyahOyuncu(r1Match.getBeyazOyuncu());
                }
                updatedRound2Matches.add(nextMatch);
            }
        }
        if (!updatedRound2Matches.isEmpty()) {
            macRepository.saveAll(updatedRound2Matches);
        }

        return buildBracketResponse(turnuva, savedRounds, savedMatchesByRound, bracketSize);
    }

    @Transactional(readOnly = true)
    public BracketResponse getBracket(Integer turnuvaId) {
        Turnuva turnuva = turnuvaRepository.findById(turnuvaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId));

        if (!KNOCKOUT_TYPE.equals(turnuva.getTurnuvaTipi())) {
            throw new BusinessRuleException(
                    "Eleme agaci goruntuleme yalnizca ELEME tipindeki turnuvalarda kullanilabilir (mevcut: "
                            + turnuva.getTurnuvaTipi() + ")."
            );
        }

        List<Tur> rounds = turRepository.findByTurnuvaTurnuvaIdOrderByTurNoAsc(turnuvaId);
        List<Mac> allMatches = macRepository.findByTurnuvaIdWithDetails(turnuvaId);

        Map<Integer, List<Mac>> matchesByRound = new LinkedHashMap<>();
        for (Tur round : rounds) {
            matchesByRound.put(round.getTurNo(), new ArrayList<>());
        }
        for (Mac mac : allMatches) {
            matchesByRound.computeIfAbsent(mac.getTur().getTurNo(), k -> new ArrayList<>()).add(mac);
        }

        int bracketSize = 0;
        if (!rounds.isEmpty()) {
            List<Mac> firstRoundMatches = matchesByRound.getOrDefault(1, Collections.emptyList());
            bracketSize = firstRoundMatches.size() * 2;
            if (bracketSize == 0) {
                bracketSize = 1 << rounds.size();
            }
        }

        return buildBracketResponse(turnuva, rounds, matchesByRound, bracketSize);
    }

    public List<Integer> buildSeedOrder(int bracketSize) {
        List<Integer> seeds = List.of(1, 2);
        int currentSize = 2;
        while (currentSize < bracketSize) {
            int nextSize = currentSize * 2;
            List<Integer> expanded = new ArrayList<>(nextSize);
            for (int seed : seeds) {
                expanded.add(seed);
                expanded.add((nextSize + 1) - seed);
            }
            seeds = expanded;
            currentSize = nextSize;
        }
        return seeds;
    }

    public String resolveRoundLabel(int matchCountInRound, int turNo) {
        return switch (matchCountInRound) {
            case 1 -> "Final";
            case 2 -> "Yarı Final";
            case 4 -> "Çeyrek Final";
            case 8 -> "Son 16";
            case 16 -> "Son 32";
            case 32 -> "Son 64";
            default -> "Tur " + turNo;
        };
    }

    private int effectiveSeedElo(TurnuvaKatilimci tk) {
        if (tk.getBaslangicElo() != null) {
            return tk.getBaslangicElo();
        }
        return tk.getKullanici().getEloPuani() != null ? tk.getKullanici().getEloPuani() : 1200;
    }

    private BracketResponse buildBracketResponse(
            Turnuva turnuva,
            List<Tur> rounds,
            Map<Integer, List<Mac>> matchesByRound,
            int bracketSize
    ) {
        List<Tur> sortedRounds = new ArrayList<>(rounds);
        sortedRounds.sort(Comparator.comparingInt(Tur::getTurNo));

        Integer championId = null;
        String championName = null;

        List<BracketRoundResponse> roundResponses = new ArrayList<>(sortedRounds.size());
        for (Tur round : sortedRounds) {
            List<Mac> roundMatches = matchesByRound.getOrDefault(round.getTurNo(), Collections.emptyList());
            String label = resolveRoundLabel(roundMatches.size(), round.getTurNo());

            List<BracketMatchResponse> matchResponses = new ArrayList<>(roundMatches.size());
            for (int i = 0; i < roundMatches.size(); i++) {
                Mac mac = roundMatches.get(i);
                BracketMatchResponse matchResp = toBracketMatchResponse(mac, i + 1);
                matchResponses.add(matchResp);

                if (mac.getSonrakiMac() == null && matchResp.kazananId() != null) {
                    championId = matchResp.kazananId();
                    championName = matchResp.kazananAdSoyad();
                }
            }

            roundResponses.add(new BracketRoundResponse(
                    round.getTurId(),
                    round.getTurNo(),
                    label,
                    round.getDurum(),
                    matchResponses
            ));
        }

        return new BracketResponse(
                turnuva.getTurnuvaId(),
                turnuva.getTurnuvaAdi(),
                turnuva.getTurnuvaTipi(),
                turnuva.getDurum(),
                turnuva.getToplamTurSayisi(),
                bracketSize,
                championId,
                championName,
                roundResponses
        );
    }

    private BracketMatchResponse toBracketMatchResponse(Mac mac, int macSirasi) {
        Tur tur = mac.getTur();
        Masa masa = mac.getMasa();
        SalonBolgesi bolge = masa != null ? masa.getBolge() : null;
        Kullanici beyaz = mac.getBeyazOyuncu();
        Kullanici siyah = mac.getSiyahOyuncu();
        Kullanici onaylayan = mac.getOnaylayan();
        Mac sonrakiMac = mac.getSonrakiMac();

        boolean bay = beyaz != null && siyah == null && MATCH_APPROVED.equals(mac.getOnayDurumu());

        Kullanici winner = null;
        if (MATCH_APPROVED.equals(mac.getOnayDurumu())) {
            if ("1-0".equals(mac.getSonuc())) {
                winner = beyaz;
            } else if ("0-1".equals(mac.getSonuc())) {
                winner = siyah;
            }
        }

        return new BracketMatchResponse(
                mac.getMacId(),
                tur != null ? tur.getTurId() : null,
                tur != null ? tur.getTurNo() : null,
                macSirasi,
                sonrakiMac != null ? sonrakiMac.getMacId() : null,
                mac.getSonrakiMacRengi(),
                masa != null ? masa.getMasaId() : null,
                bolge != null ? bolge.getBolgeId() : null,
                bolge != null ? bolge.getBolgeAdi() : null,
                masa != null ? masa.getMasaNo() : null,
                beyaz != null ? beyaz.getKullaniciId() : null,
                beyaz != null ? beyaz.getAdSoyad() : null,
                beyaz != null ? beyaz.getEloPuani() : null,
                siyah != null ? siyah.getKullaniciId() : null,
                siyah != null ? siyah.getAdSoyad() : null,
                siyah != null ? siyah.getEloPuani() : null,
                mac.getSonuc(),
                mac.getOnayDurumu(),
                onaylayan != null ? onaylayan.getKullaniciId() : null,
                onaylayan != null ? onaylayan.getAdSoyad() : null,
                winner != null ? winner.getKullaniciId() : null,
                winner != null ? winner.getAdSoyad() : null,
                bay
        );
    }
}
