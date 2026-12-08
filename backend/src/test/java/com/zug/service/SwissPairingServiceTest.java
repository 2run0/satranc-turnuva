package com.zug.service;

import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.entity.TurnuvaKatilimciId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwissPairingServiceTest {

    private StandingsService standingsService;
    private SwissPairingService swissPairingService;

    @BeforeEach
    void setUp() {
        standingsService = new StandingsService(null, null, null);
        swissPairingService = new SwissPairingService();
    }

    @Test
    void eightPlayerMultiRoundSimulation_noRematchesAndBalancedColors() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(1)
                .turnuvaAdi("8 Oyunculu Test")
                .turnuvaTipi("ISVICRE")
                .toplamTurSayisi(4)
                .durum("DEVAM")
                .build();

        List<TurnuvaKatilimci> participants = createParticipants(turnuva, 8);
        List<Mac> allMatches = new ArrayList<>();
        Set<String> seenPairs = new HashSet<>();
        int nextMacId = 1;

        for (int roundNo = 1; roundNo <= 4; roundNo++) {
            Map<Integer, PlayerStats> statsMap = standingsService.calculatePlayerStats(participants, allMatches);
            List<PlayerStats> activePlayers = statsMap.values().stream()
                    .filter(PlayerStats::aktif)
                    .toList();

            SwissPairingService.PairingResult pairingResult =
                    swissPairingService.generatePairings(roundNo, activePlayers);

            assertNull(pairingResult.byePlayer(), "Cift sayili oyuncu havuzunda BAY olmamalidir.");
            assertEquals(4, pairingResult.matches().size(), "8 oyuncu 4 mac uretmelidir.");

            // 1. turda ust yari (1..4) vs alt yari (5..8) eslesmesini dogrula
            if (roundNo == 1) {
                for (SwissPairingService.PairedMatch match : pairingResult.matches()) {
                    int diff = Math.abs(match.beyaz().kullaniciId() - match.siyah().kullaniciId());
                    assertEquals(4, diff, "1. turda ust yari ile alt yari eslesmelidir (1-5, 2-6, 3-7, 4-8).");
                }
            }

            Tur tur = Tur.builder().turId(roundNo).turnuva(turnuva).turNo(roundNo).durum("TAMAMLANDI").build();
            Set<Integer> pairedInRound = new HashSet<>();

            for (int i = 0; i < pairingResult.matches().size(); i++) {
                SwissPairingService.PairedMatch pm = pairingResult.matches().get(i);
                Integer wId = pm.beyaz().kullaniciId();
                Integer bId = pm.siyah().kullaniciId();

                assertTrue(pairedInRound.add(wId), "Ayni turda oyuncu birden fazla maca atanamaz.");
                assertTrue(pairedInRound.add(bId), "Ayni turda oyuncu birden fazla maca atanamaz.");

                String pairKey = Math.min(wId, bId) + "-" + Math.max(wId, bId);
                assertTrue(
                        seenPairs.add(pairKey),
                        "Tekrar eslesme tespit edildi (Tur " + roundNo + "): " + pairKey
                );

                // Deterministik karma sonuclar (galibiyet / beraberlik / maglubiyet)
                String result = switch ((roundNo + i) % 3) {
                    case 0 -> "1-0";
                    case 1 -> "1/2-1/2";
                    default -> "0-1";
                };

                allMatches.add(Mac.builder()
                        .macId(nextMacId++)
                        .tur(tur)
                        .beyazOyuncu(pm.beyaz().kullanici())
                        .siyahOyuncu(pm.siyah().kullanici())
                        .sonuc(result)
                        .onayDurumu("ONAYLANDI")
                        .build());
            }

            assertEquals(8, pairedInRound.size(), "Her turda tum 8 oyuncu eslesmelidir.");
        }

        // 4 tur sonunda renk dengesi ve uclu ayni renk yasagi dogrulamasi
        Map<Integer, PlayerStats> finalStats = standingsService.calculatePlayerStats(participants, allMatches);
        for (PlayerStats stats : finalStats.values()) {
            assertEquals(4, stats.oynananMac(), "Her oyuncu 4 mac oynamalidir.");
            assertTrue(
                    Math.abs(stats.beyazSayisi() - stats.siyahSayisi()) <= 2,
                    "Renk dengesi asildi (oyuncu " + stats.kullaniciId() + "): B="
                            + stats.beyazSayisi() + ", S=" + stats.siyahSayisi()
            );
            assertFalse(
                    hasThreeConsecutiveSameColors(stats.colorHistory()),
                    "Ust uste 3 ayni renk tespit edildi (oyuncu " + stats.kullaniciId() + "): "
                            + stats.colorHistory()
            );
        }
    }

    @Test
    void sevenPlayerOddSimulation_uniqueByePlayerEachRoundAndNoRematches() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(2)
                .turnuvaAdi("7 Oyunculu Tek Sayili Test")
                .turnuvaTipi("ISVICRE")
                .toplamTurSayisi(4)
                .durum("DEVAM")
                .build();

        List<TurnuvaKatilimci> participants = createParticipants(turnuva, 7);
        List<Mac> allMatches = new ArrayList<>();
        Set<Integer> byeRecipients = new HashSet<>();
        Set<String> seenPairs = new HashSet<>();
        int nextMacId = 1;

        for (int roundNo = 1; roundNo <= 4; roundNo++) {
            Map<Integer, PlayerStats> statsMap = standingsService.calculatePlayerStats(participants, allMatches);
            List<PlayerStats> activePlayers = statsMap.values().stream()
                    .filter(PlayerStats::aktif)
                    .toList();

            SwissPairingService.PairingResult pairingResult =
                    swissPairingService.generatePairings(roundNo, activePlayers);

            assertNotNull(pairingResult.byePlayer(), "Tek sayili turda bir BAY oyuncusu olmalidir.");
            assertEquals(3, pairingResult.matches().size(), "7 oyuncu 3 gercek mac + 1 BAY uretmelidir.");

            Integer byePlayerId = pairingResult.byePlayer().kullaniciId();
            if (roundNo == 1) {
                assertEquals(7, byePlayerId, "1. turda en dusuk ELO'lu oyuncu (id=7) BAY almalidir.");
            }
            assertTrue(
                    byeRecipients.add(byePlayerId),
                    "Her turda farkli bir oyuncuya BAY verilmelidir (tekrar: " + byePlayerId + ")."
            );

            Tur tur = Tur.builder().turId(roundNo).turnuva(turnuva).turNo(roundNo).durum("TAMAMLANDI").build();

            for (int i = 0; i < pairingResult.matches().size(); i++) {
                SwissPairingService.PairedMatch pm = pairingResult.matches().get(i);
                Integer wId = pm.beyaz().kullaniciId();
                Integer bId = pm.siyah().kullaniciId();

                String pairKey = Math.min(wId, bId) + "-" + Math.max(wId, bId);
                assertTrue(
                        seenPairs.add(pairKey),
                        "Tekrar eslesme tespit edildi (Tur " + roundNo + "): " + pairKey
                );

                allMatches.add(Mac.builder()
                        .macId(nextMacId++)
                        .tur(tur)
                        .beyazOyuncu(pm.beyaz().kullanici())
                        .siyahOyuncu(pm.siyah().kullanici())
                        .sonuc(i % 2 == 0 ? "1-0" : "0-1")
                        .onayDurumu("ONAYLANDI")
                        .build());
            }

            // BAY maci: siyahOyuncu = null, masa = null, sonuc = 1-0, onayDurumu = ONAYLANDI
            allMatches.add(Mac.builder()
                    .macId(nextMacId++)
                    .tur(tur)
                    .masa(null)
                    .beyazOyuncu(pairingResult.byePlayer().kullanici())
                    .siyahOyuncu(null)
                    .sonuc("1-0")
                    .onayDurumu("ONAYLANDI")
                    .build());
        }

        assertEquals(4, byeRecipients.size(), "4 turda 4 farkli oyuncu BAY almalidir.");

        Map<Integer, PlayerStats> finalStats = standingsService.calculatePlayerStats(participants, allMatches);
        for (Integer byeId : byeRecipients) {
            assertEquals(1, finalStats.get(byeId).baySayisi());
            assertTrue(finalStats.get(byeId).puan() >= 1.0, "BAY alan oyuncu en az 1.0 puana sahip olmalidir.");
        }
    }

    private boolean hasThreeConsecutiveSameColors(List<Character> history) {
        for (int i = 2; i < history.size(); i++) {
            if (history.get(i).equals(history.get(i - 1))
                    && history.get(i).equals(history.get(i - 2))) {
                return true;
            }
        }
        return false;
    }

    private List<TurnuvaKatilimci> createParticipants(Turnuva turnuva, int count) {
        List<TurnuvaKatilimci> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            int elo = 2100 - (i * 50);
            Kullanici user = Kullanici.builder()
                    .kullaniciId(i)
                    .kullaniciAdi("oyuncu" + i)
                    .sifreHash("hash")
                    .adSoyad("Oyuncu " + i)
                    .rol("OYUNCU")
                    .eloPuani(elo)
                    .build();
            list.add(TurnuvaKatilimci.builder()
                    .id(new TurnuvaKatilimciId(turnuva.getTurnuvaId(), i))
                    .turnuva(turnuva)
                    .kullanici(user)
                    .aktif(true)
                    .baslangicElo(elo)
                    .build());
        }
        return list;
    }
}
