package com.zug.service;

import com.zug.dto.MacResponse;
import com.zug.dto.MacResultUpdateRequest;
import com.zug.dto.TurDetailResponse;
import com.zug.dto.TurSummaryResponse;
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
import com.zug.repository.KullaniciRepository;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TurMacService {

    private static final String SWISS_TYPE = "ISVICRE";
    private static final String KNOCKOUT_TYPE = "ELEME";
    private static final String TOURNAMENT_READY = "HAZIRLIK";
    private static final String TOURNAMENT_LIVE = "DEVAM";
    private static final String TOURNAMENT_FINISHED = "BITTI";

    private static final String ROUND_WAITING = "BEKLEMEDE";
    private static final String ROUND_LIVE = "OYNANIYOR";
    private static final String ROUND_DONE = "TAMAMLANDI";

    private static final String MATCH_PENDING = "BEKLEMEDE";
    private static final String MATCH_DISPUTED = "ITIRAZ";
    private static final String MATCH_APPROVED = "ONAYLANDI";

    private static final String BOARD_AVAILABLE = "MUSAIT";
    private static final String BOARD_OCCUPIED = "DOLU";
    private static final String BOARD_MAINTENANCE = "BAKIMDA";

    private static final String COLOR_WHITE = "BEYAZ";
    private static final String COLOR_BLACK = "SIYAH";

    private static final String REFEREE_ROLE = "BAS_HAKEM";

    private static final Set<String> VALID_RESULTS = Set.of("1-0", "0-1", "1/2-1/2");
    private static final Set<String> VALID_APPROVAL_STATUSES = Set.of(MATCH_PENDING, MATCH_DISPUTED, MATCH_APPROVED);

    private final TurnuvaRepository turnuvaRepository;
    private final TurnuvaKatilimciRepository katilimciRepository;
    private final TurRepository turRepository;
    private final MacRepository macRepository;
    private final MasaRepository masaRepository;
    private final KullaniciRepository kullaniciRepository;
    private final StandingsService standingsService;
    private final SwissPairingService swissPairingService;
    private final BoardAllocationService boardAllocationService;

    @Transactional
    public TurDetailResponse startNextRound(Integer turnuvaId) {
        Turnuva turnuva = turnuvaRepository.findById(turnuvaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId));

        if (!SWISS_TYPE.equals(turnuva.getTurnuvaTipi())) {
            throw new BusinessRuleException(
                    "Otomatik Isvicre eslestirmesi yalnizca ISVICRE tipindeki turnuvalarda calisir (mevcut: "
                            + turnuva.getTurnuvaTipi() + ")."
            );
        }

        if (TOURNAMENT_FINISHED.equals(turnuva.getDurum())) {
            throw new ConflictException("Turnuva zaten tamamlanmis (BITTI). Yeni tur baslatilamaz.");
        }

        Tur lastRound = turRepository.findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(turnuvaId).orElse(null);
        int nextRoundNo = 1;
        if (lastRound != null) {
            long unapprovedInLastRound = macRepository.countByTurTurIdAndOnayDurumuNot(
                    lastRound.getTurId(),
                    MATCH_APPROVED
            );
            if (!ROUND_DONE.equals(lastRound.getDurum()) || unapprovedInLastRound > 0) {
                throw new ConflictException(
                        "Onceki tur (Tur " + lastRound.getTurNo()
                                + ") tamamlanmadan ve tum maclari onaylanmadan yeni tur baslatilamaz."
                );
            }
            if (lastRound.getTurNo() >= turnuva.getToplamTurSayisi()) {
                throw new ConflictException(
                        "Turnuvanin toplam tur sayisina (" + turnuva.getToplamTurSayisi() + ") ulasildi."
                );
            }
            nextRoundNo = lastRound.getTurNo() + 1;
        }

        List<TurnuvaKatilimci> participants = katilimciRepository.findByTurnuvaIdWithKullanici(turnuvaId);
        List<Mac> existingMatches = macRepository.findByTurnuvaIdWithDetails(turnuvaId);
        Map<Integer, PlayerStats> statsMap = standingsService.calculatePlayerStats(participants, existingMatches);

        List<PlayerStats> activePlayers = statsMap.values().stream()
                .filter(PlayerStats::aktif)
                .toList();

        SwissPairingService.PairingResult pairingResult =
                swissPairingService.generatePairings(nextRoundNo, activePlayers);

        List<Masa> availableBoards = masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc();
        List<Masa> allocatedBoards = boardAllocationService.allocateBoards(
                pairingResult.matches().size(),
                availableBoards
        );

        Tur newRound = turRepository.save(Tur.builder()
                .turnuva(turnuva)
                .turNo(nextRoundNo)
                .baslangicTar(LocalDateTime.now())
                .durum(ROUND_LIVE)
                .build());

        List<Mac> matchesToSave = new ArrayList<>(
                pairingResult.matches().size() + (pairingResult.byePlayer() != null ? 1 : 0)
        );

        for (int i = 0; i < pairingResult.matches().size(); i++) {
            SwissPairingService.PairedMatch pair = pairingResult.matches().get(i);
            Masa board = allocatedBoards.get(i);
            matchesToSave.add(Mac.builder()
                    .tur(newRound)
                    .masa(board)
                    .beyazOyuncu(pair.beyaz().kullanici())
                    .siyahOyuncu(pair.siyah().kullanici())
                    .sonuc(null)
                    .onayDurumu(MATCH_PENDING)
                    .build());
        }

        if (pairingResult.byePlayer() != null) {
            matchesToSave.add(Mac.builder()
                    .tur(newRound)
                    .masa(null)
                    .beyazOyuncu(pairingResult.byePlayer().kullanici())
                    .siyahOyuncu(null)
                    .sonuc("1-0")
                    .onayDurumu(MATCH_APPROVED)
                    .build());
        }

        // 01_schema.sql trg_kontrol_mac_kurallari BEFORE INSERT trigger'i masanin MUSAIT olmasini kontrol eder;
        // bu nedenle maclar once kaydedilip flush edilir, ardindan masa durumlari DOLU olarak senkronize edilir.
        List<Mac> savedMatches = macRepository.saveAllAndFlush(matchesToSave);

        for (Masa board : allocatedBoards) {
            board.setDurum(BOARD_OCCUPIED);
        }
        if (!allocatedBoards.isEmpty()) {
            masaRepository.saveAll(allocatedBoards);
        }

        if (TOURNAMENT_READY.equals(turnuva.getDurum())) {
            turnuva.setDurum(TOURNAMENT_LIVE);
            turnuvaRepository.save(turnuva);
        }

        List<MacResponse> matchResponses = savedMatches.stream()
                .map(this::toMacResponse)
                .toList();

        return new TurDetailResponse(
                newRound.getTurId(),
                turnuvaId,
                newRound.getTurNo(),
                newRound.getBaslangicTar(),
                newRound.getDurum(),
                matchResponses
        );
    }

    @Transactional(readOnly = true)
    public List<TurSummaryResponse> getRounds(Integer turnuvaId) {
        ensureTournamentExists(turnuvaId);
        return turRepository.findByTurnuvaTurnuvaIdOrderByTurNoAsc(turnuvaId).stream()
                .map(tur -> {
                    Integer turId = tur.getTurId();
                    long total = macRepository.countByTurTurId(turId);
                    long approved = macRepository.countByTurTurIdAndOnayDurumu(turId, MATCH_APPROVED);
                    long pending = macRepository.countByTurTurIdAndOnayDurumu(turId, MATCH_PENDING);
                    long disputed = macRepository.countByTurTurIdAndOnayDurumu(turId, MATCH_DISPUTED);
                    return new TurSummaryResponse(
                            turId,
                            turnuvaId,
                            tur.getTurNo(),
                            tur.getBaslangicTar(),
                            tur.getDurum(),
                            total,
                            approved,
                            pending,
                            disputed
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MacResponse> getRoundMatches(Integer turnuvaId, Integer turNo) {
        ensureTournamentExists(turnuvaId);
        Tur tur = turRepository.findByTurnuvaTurnuvaIdAndTurNo(turnuvaId, turNo)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tur bulunamadi: turnuvaId=" + turnuvaId + ", turNo=" + turNo
                ));

        return macRepository.findByTurIdWithDetails(tur.getTurId()).stream()
                .map(this::toMacResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MacResponse> getPendingMatches(Integer turnuvaId) {
        ensureTournamentExists(turnuvaId);
        return macRepository.findPendingByTurnuvaIdWithDetails(turnuvaId).stream()
                .map(this::toMacResponse)
                .toList();
    }

    @Transactional
    public MacResponse updateMatchResult(Integer macId, MacResultUpdateRequest request) {
        if (request == null) {
            throw new BusinessRuleException("Sonuc guncelleme istegi bos olamaz.");
        }

        Mac mac = macRepository.findByIdWithDetails(macId)
                .orElseThrow(() -> new ResourceNotFoundException("Mac bulunamadi: id=" + macId));

        Tur tur = mac.getTur();
        Turnuva turnuva = tur.getTurnuva();
        boolean isKnockout = KNOCKOUT_TYPE.equals(turnuva.getTurnuvaTipi());

        if (mac.getBeyazOyuncu() != null && mac.getSiyahOyuncu() == null && MATCH_APPROVED.equals(mac.getOnayDurumu())) {
            throw new BusinessRuleException("BAY macinin sonucu veya onay durumu degistirilemez.");
        }

        if (mac.getBeyazOyuncu() == null || mac.getSiyahOyuncu() == null) {
            throw new BusinessRuleException("Her iki oyuncusu belirlenmemis macin sonucu girilemez.");
        }

        if (isKnockout && mac.getSonrakiMac() != null && MATCH_APPROVED.equals(mac.getSonrakiMac().getOnayDurumu())) {
            throw new ConflictException(
                    "Ust turdaki mac (" + mac.getSonrakiMac().getMacId()
                            + ") zaten onaylandigi icin bu macin sonucu degistirilemez."
            );
        }

        String updatedResult = mac.getSonuc();
        if (request.sonuc() != null && !request.sonuc().isBlank()) {
            String normalizedResult = request.sonuc().trim();
            if (!VALID_RESULTS.contains(normalizedResult)) {
                throw new BusinessRuleException(
                        "Gecersiz mac sonucu: '" + request.sonuc()
                                + "'. Gecerli degerler: 1-0, 0-1, 1/2-1/2."
                );
            }
            if (isKnockout && "1/2-1/2".equals(normalizedResult)) {
                throw new BusinessRuleException(
                        "Eleme (ELEME) turnuvasinda beraberlik (1/2-1/2) sonucu girilemez; kazanan belirlenmelidir."
                );
            }
            updatedResult = normalizedResult;
        }

        String updatedApprovalStatus;
        if (request.onayDurumu() != null && !request.onayDurumu().isBlank()) {
            updatedApprovalStatus = request.onayDurumu().trim().toUpperCase(Locale.ROOT);
            if (!VALID_APPROVAL_STATUSES.contains(updatedApprovalStatus)) {
                throw new BusinessRuleException(
                        "Gecersiz onay durumu: '" + request.onayDurumu()
                                + "'. Gecerli degerler: BEKLEMEDE, ITIRAZ, ONAYLANDI."
                );
            }
        } else if (request.sonuc() != null && !request.sonuc().isBlank()) {
            updatedApprovalStatus = MATCH_APPROVED;
        } else {
            updatedApprovalStatus = mac.getOnayDurumu();
        }

        if (MATCH_APPROVED.equals(updatedApprovalStatus) && updatedResult == null) {
            throw new BusinessRuleException(
                    "Onaylanan mac icin sonuc (1-0, 0-1 veya 1/2-1/2) girilmesi zorunludur."
            );
        }

        if (request.onaylayanId() != null) {
            Kullanici onaylayan = kullaniciRepository.findById(request.onaylayanId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Onaylayan kullanici bulunamadi: id=" + request.onaylayanId()
                    ));
            if (!REFEREE_ROLE.equals(onaylayan.getRol())) {
                throw new BusinessRuleException(
                        "Yetkisiz islem: Sadece BAS_HAKEM rolundeki kullanici mac onaylayabilir."
                );
            }
            mac.setOnaylayan(onaylayan);
        }

        mac.setSonuc(updatedResult);
        mac.setOnayDurumu(updatedApprovalStatus);

        // PostgreSQL'de trg_mac_sonrasi_otomasyon bu flush sirasinda:
        //  (A) ONAYLANDI ise masayi MUSAIT yapar,
        //  (B) ELEME ise kazanani sonraki_mac_id slotuna yazar (veya ITIRAZ/BEKLEMEDE durumunda geri alir).
        Mac savedMac = macRepository.saveAndFlush(mac);

        // Masa durumunu JPA baglaminda senkronize et (serbest kalan masa ust tura hemen atanabilir)
        Masa masa = savedMac.getMasa();
        if (masa != null) {
            if (MATCH_APPROVED.equals(savedMac.getOnayDurumu())
                    && !BOARD_MAINTENANCE.equals(masa.getDurum())) {
                masa.setDurum(BOARD_AVAILABLE);
                masaRepository.saveAndFlush(masa);
            } else if (!MATCH_APPROVED.equals(savedMac.getOnayDurumu())
                    && BOARD_AVAILABLE.equals(masa.getDurum())) {
                masa.setDurum(BOARD_OCCUPIED);
                masaRepository.saveAndFlush(masa);
            }
        }

        // ELEME turnuvasinda ust tura kazanan ilerletme + hazir ust tur macina masa atama
        if (isKnockout && savedMac.getSonrakiMac() != null) {
            advanceKnockoutWinnerAndPrepareNextMatch(savedMac);
        }

        // Tur ve turnuva tamamlanma kontrolu
        long unapprovedCount = macRepository.countByTurTurIdAndOnayDurumuNot(tur.getTurId(), MATCH_APPROVED);

        if (unapprovedCount == 0) {
            if (!ROUND_DONE.equals(tur.getDurum())) {
                tur.setDurum(ROUND_DONE);
                turRepository.save(tur);
            }
            boolean isFinalRoundCompleted = isKnockout
                    ? (savedMac.getSonrakiMac() == null && MATCH_APPROVED.equals(savedMac.getOnayDurumu()))
                    : (tur.getTurNo() >= turnuva.getToplamTurSayisi());
            if (isFinalRoundCompleted && !TOURNAMENT_FINISHED.equals(turnuva.getDurum())) {
                turnuva.setDurum(TOURNAMENT_FINISHED);
                turnuvaRepository.save(turnuva);
            }
        } else if (ROUND_DONE.equals(tur.getDurum())) {
            tur.setDurum(ROUND_LIVE);
            turRepository.save(tur);
        }

        return toMacResponse(savedMac);
    }

    private void advanceKnockoutWinnerAndPrepareNextMatch(Mac completedMatch) {
        Mac nextMatch = completedMatch.getSonrakiMac();
        Kullanici winner = null;
        if (MATCH_APPROVED.equals(completedMatch.getOnayDurumu())) {
            if ("1-0".equals(completedMatch.getSonuc())) {
                winner = completedMatch.getBeyazOyuncu();
            } else if ("0-1".equals(completedMatch.getSonuc())) {
                winner = completedMatch.getSiyahOyuncu();
            }
        }

        // JPA baglami ve Mockito birim testleri icin slotu guncelle
        // (DB trigger'i ayni degeri zaten yazdigi ve nextMatch.onay_durumu degismedigi icin cakisMA Olmaz)
        if (COLOR_WHITE.equals(completedMatch.getSonrakiMacRengi())) {
            nextMatch.setBeyazOyuncu(winner);
        } else if (COLOR_BLACK.equals(completedMatch.getSonrakiMacRengi())) {
            nextMatch.setSiyahOyuncu(winner);
        }

        boolean bothPlayersReady = nextMatch.getBeyazOyuncu() != null && nextMatch.getSiyahOyuncu() != null;
        Masa assignedNextBoard = null;

        if (bothPlayersReady && nextMatch.getMasa() == null) {
            List<Masa> availableBoards = masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc();
            if (!availableBoards.isEmpty()) {
                assignedNextBoard = availableBoards.get(0);
                nextMatch.setMasa(assignedNextBoard);
            }
        }

        // Once maci flush et (yeni masa atandiysa BEFORE INSERT/UPDATE trigger'i masanin MUSAIT oldugunu gorur)
        macRepository.saveAndFlush(nextMatch);

        if (assignedNextBoard != null) {
            assignedNextBoard.setDurum(BOARD_OCCUPIED);
            masaRepository.save(assignedNextBoard);
        }

        if (bothPlayersReady && nextMatch.getTur() != null && ROUND_WAITING.equals(nextMatch.getTur().getDurum())) {
            Tur nextTur = nextMatch.getTur();
            nextTur.setDurum(ROUND_LIVE);
            if (nextTur.getBaslangicTar() == null) {
                nextTur.setBaslangicTar(LocalDateTime.now());
            }
            turRepository.save(nextTur);
        }
    }

    private void ensureTournamentExists(Integer turnuvaId) {
        if (!turnuvaRepository.existsById(turnuvaId)) {
            throw new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId);
        }
    }

    private MacResponse toMacResponse(Mac mac) {
        Tur tur = mac.getTur();
        Masa masa = mac.getMasa();
        SalonBolgesi bolge = masa != null ? masa.getBolge() : null;
        Kullanici beyaz = mac.getBeyazOyuncu();
        Kullanici siyah = mac.getSiyahOyuncu();
        Kullanici onaylayan = mac.getOnaylayan();
        boolean bay = beyaz != null && siyah == null && MATCH_APPROVED.equals(mac.getOnayDurumu());

        return new MacResponse(
                mac.getMacId(),
                tur != null ? tur.getTurId() : null,
                tur != null ? tur.getTurNo() : null,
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
                bay
        );
    }
}
