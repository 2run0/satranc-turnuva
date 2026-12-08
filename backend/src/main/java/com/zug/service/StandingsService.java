package com.zug.service;

import com.zug.dto.PuanTablosuRowResponse;
import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.exception.ResourceNotFoundException;
import com.zug.repository.MacRepository;
import com.zug.repository.TurnuvaKatilimciRepository;
import com.zug.repository.TurnuvaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StandingsService {

    private static final String APPROVED_STATUS = "ONAYLANDI";

    private final TurnuvaRepository turnuvaRepository;
    private final TurnuvaKatilimciRepository katilimciRepository;
    private final MacRepository macRepository;

    @Transactional(readOnly = true)
    public List<PuanTablosuRowResponse> getStandings(Integer turnuvaId) {
        if (!turnuvaRepository.existsById(turnuvaId)) {
            throw new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId);
        }

        List<TurnuvaKatilimci> participants = katilimciRepository.findByTurnuvaIdWithKullanici(turnuvaId);
        List<Mac> matches = macRepository.findByTurnuvaIdWithDetails(turnuvaId);
        return calculateStandings(participants, matches);
    }

    public List<PuanTablosuRowResponse> calculateStandings(
            List<TurnuvaKatilimci> participants,
            List<Mac> matches
    ) {
        Map<Integer, PlayerStats> statsMap = calculatePlayerStats(participants, matches);

        List<PlayerStats> sorted = new ArrayList<>(statsMap.values());
        sorted.sort(Comparator
                .comparingDouble(PlayerStats::puan).reversed()
                .thenComparing(Comparator.comparingDouble(PlayerStats::buchholz).reversed())
                .thenComparing(Comparator.comparingInt(PlayerStats::galibiyet).reversed())
                .thenComparing(Comparator.comparingInt(PlayerStats::baslangicElo).reversed())
                .thenComparing(PlayerStats::kullaniciId));

        List<PuanTablosuRowResponse> rows = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            PlayerStats s = sorted.get(i);
            Kullanici k = s.kullanici();
            rows.add(new PuanTablosuRowResponse(
                    i + 1,
                    k.getKullaniciId(),
                    k.getKullaniciAdi(),
                    k.getAdSoyad(),
                    s.baslangicElo(),
                    k.getEloPuani(),
                    s.aktif(),
                    s.oynananMac(),
                    s.galibiyet(),
                    s.beraberlik(),
                    s.maglubiyet(),
                    s.baySayisi(),
                    s.beyazSayisi(),
                    s.siyahSayisi(),
                    s.puan(),
                    s.buchholz()
            ));
        }
        return rows;
    }

    public Map<Integer, PlayerStats> calculatePlayerStats(
            List<TurnuvaKatilimci> participants,
            List<Mac> matches
    ) {
        Map<Integer, MutableStats> mutableMap = new LinkedHashMap<>();

        for (TurnuvaKatilimci tk : participants) {
            Kullanici k = tk.getKullanici();
            int baslangicElo = tk.getBaslangicElo() != null
                    ? tk.getBaslangicElo()
                    : (k.getEloPuani() != null ? k.getEloPuani() : 1200);
            boolean aktif = Boolean.TRUE.equals(tk.getAktif());
            mutableMap.put(k.getKullaniciId(), new MutableStats(k, baslangicElo, aktif));
        }

        // 1. Gecis: Onaylanmis maclardan puan, renk gecmisi ve rakip listesi hesapla
        List<Mac> orderedMatches = new ArrayList<>(matches);
        orderedMatches.sort(Comparator
                .comparingInt((Mac m) -> m.getTur() != null && m.getTur().getTurNo() != null
                        ? m.getTur().getTurNo()
                        : 0)
                .thenComparingInt(m -> m.getMacId() != null ? m.getMacId() : 0));

        for (Mac mac : orderedMatches) {
            if (!APPROVED_STATUS.equals(mac.getOnayDurumu()) || mac.getSonuc() == null) {
                continue;
            }

            Kullanici beyaz = mac.getBeyazOyuncu();
            Kullanici siyah = mac.getSiyahOyuncu();

            // BAY maci: siyahOyuncu == null, beyaz oyuncu 1.0 puan alir
            if (beyaz != null && siyah == null) {
                MutableStats whiteStats = mutableMap.get(beyaz.getKullaniciId());
                if (whiteStats != null) {
                    whiteStats.baySayisi++;
                    whiteStats.puan += 1.0;
                }
                continue;
            }

            if (beyaz == null || siyah == null) {
                continue;
            }

            MutableStats whiteStats = mutableMap.get(beyaz.getKullaniciId());
            MutableStats blackStats = mutableMap.get(siyah.getKullaniciId());

            if (whiteStats != null) {
                whiteStats.oynananMac++;
                whiteStats.beyazSayisi++;
                whiteStats.colorHistory.add('W');
                whiteStats.playedOpponentIds.add(siyah.getKullaniciId());
                whiteStats.buchholzOpponentIds.add(siyah.getKullaniciId());
            }

            if (blackStats != null) {
                blackStats.oynananMac++;
                blackStats.siyahSayisi++;
                blackStats.colorHistory.add('B');
                blackStats.playedOpponentIds.add(beyaz.getKullaniciId());
                blackStats.buchholzOpponentIds.add(beyaz.getKullaniciId());
            }

            switch (mac.getSonuc()) {
                case "1-0" -> {
                    if (whiteStats != null) {
                        whiteStats.puan += 1.0;
                        whiteStats.galibiyet++;
                    }
                    if (blackStats != null) {
                        blackStats.maglubiyet++;
                    }
                }
                case "0-1" -> {
                    if (blackStats != null) {
                        blackStats.puan += 1.0;
                        blackStats.galibiyet++;
                    }
                    if (whiteStats != null) {
                        whiteStats.maglubiyet++;
                    }
                }
                case "1/2-1/2" -> {
                    if (whiteStats != null) {
                        whiteStats.puan += 0.5;
                        whiteStats.beraberlik++;
                    }
                    if (blackStats != null) {
                        blackStats.puan += 0.5;
                        blackStats.beraberlik++;
                    }
                }
                default -> {
                }
            }
        }

        // 2. Gecis: Buchholz = karsilasilan rakiplerin toplam puanlari
        Map<Integer, PlayerStats> result = new HashMap<>();
        for (Map.Entry<Integer, MutableStats> entry : mutableMap.entrySet()) {
            MutableStats ms = entry.getValue();
            double buchholz = 0.0;
            for (Integer opponentId : ms.buchholzOpponentIds) {
                MutableStats opp = mutableMap.get(opponentId);
                if (opp != null) {
                    buchholz += opp.puan;
                }
            }

            result.put(entry.getKey(), new PlayerStats(
                    ms.kullanici,
                    ms.baslangicElo,
                    ms.aktif,
                    ms.oynananMac,
                    ms.galibiyet,
                    ms.beraberlik,
                    ms.maglubiyet,
                    ms.baySayisi,
                    ms.beyazSayisi,
                    ms.siyahSayisi,
                    ms.puan,
                    buchholz,
                    List.copyOf(ms.colorHistory),
                    Set.copyOf(ms.playedOpponentIds)
            ));
        }

        return result;
    }

    private static final class MutableStats {
        final Kullanici kullanici;
        final int baslangicElo;
        final boolean aktif;
        int oynananMac = 0;
        int galibiyet = 0;
        int beraberlik = 0;
        int maglubiyet = 0;
        int baySayisi = 0;
        int beyazSayisi = 0;
        int siyahSayisi = 0;
        double puan = 0.0;
        final List<Character> colorHistory = new ArrayList<>();
        final Set<Integer> playedOpponentIds = new HashSet<>();
        final List<Integer> buchholzOpponentIds = new ArrayList<>();

        MutableStats(Kullanici kullanici, int baslangicElo, boolean aktif) {
            this.kullanici = kullanici;
            this.baslangicElo = baslangicElo;
            this.aktif = aktif;
        }
    }
}
