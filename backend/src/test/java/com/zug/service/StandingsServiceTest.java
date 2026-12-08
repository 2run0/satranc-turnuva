package com.zug.service;

import com.zug.dto.PuanTablosuRowResponse;
import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.entity.TurnuvaKatilimciId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StandingsServiceTest {

    private StandingsService standingsService;

    @BeforeEach
    void setUp() {
        standingsService = new StandingsService(null, null, null);
    }

    @Test
    void buchholzBreaksScoreTieCorrectlyAndIgnoresUnapprovedMatches() {
        Turnuva turnuva = Turnuva.builder().turnuvaId(1).turnuvaAdi("Buchholz Test").turnuvaTipi("ISVICRE").build();

        Kullanici p1 = user(1, "p1", "Oyuncu 1", 2000);
        Kullanici p2 = user(2, "p2", "Oyuncu 2", 1900);
        Kullanici p3 = user(3, "p3", "Oyuncu 3", 1800);
        Kullanici p4 = user(4, "p4", "Oyuncu 4", 1700);

        List<TurnuvaKatilimci> participants = List.of(
                participant(turnuva, p1, 2000),
                participant(turnuva, p2, 1900),
                participant(turnuva, p3, 1800),
                participant(turnuva, p4, 1700)
        );

        Tur r1 = Tur.builder().turId(1).turnuva(turnuva).turNo(1).durum("TAMAMLANDI").build();
        Tur r2 = Tur.builder().turId(2).turnuva(turnuva).turNo(2).durum("TAMAMLANDI").build();
        Tur r3 = Tur.builder().turId(3).turnuva(turnuva).turNo(3).durum("OYNANIYOR").build();

        // Tur 1: p1 (1-0) p3, p2 (1-0) p4
        // Tur 2: p1 (1-0) p2, p3 (1-0) p4
        // Toplam Puanlar:
        //   p1 = 2.0 (rakipler: p3[1.0], p2[1.0] -> BH = 2.0)
        //   p2 = 1.0 (rakipler: p4[0.0], p1[2.0] -> BH = 2.0)
        //   p3 = 1.0 (rakipler: p1[2.0], p4[0.0] -> BH = 2.0)
        // Tur 2'yi degistirelim ki p2 ve p3 ayni puanda FARKLI Buchholz'a sahip olsun:
        //   Tur 1: p1 (1-0) p4, p2 (1-0) p3
        //   Tur 2: p1 (1-0) p2, p3 (1-0) p4
        //   Tur 3 (onaysiz): p4 (1-0) p1 -> BEKLEMEDE oldugu icin hesaba katilmamali!
        // Hesap:
        //   p1 = 2.0, rakipler: p4 (0.0), p2 (1.0) -> BH = 1.0
        //   p2 = 1.0, rakipler: p3 (1.0), p1 (2.0) -> BH = 3.0  (daha yuksek BH -> 2. sira!)
        //   p3 = 1.0, rakipler: p2 (1.0), p4 (0.0) -> BH = 1.0  (daha dusuk BH -> 3. sira!)
        //   p4 = 0.0, rakipler: p1 (2.0), p3 (1.0) -> BH = 3.0
        List<Mac> matches = List.of(
                Mac.builder().macId(1).tur(r1).beyazOyuncu(p1).siyahOyuncu(p4).sonuc("1-0").onayDurumu("ONAYLANDI").build(),
                Mac.builder().macId(2).tur(r1).beyazOyuncu(p2).siyahOyuncu(p3).sonuc("1-0").onayDurumu("ONAYLANDI").build(),
                Mac.builder().macId(3).tur(r2).beyazOyuncu(p1).siyahOyuncu(p2).sonuc("1-0").onayDurumu("ONAYLANDI").build(),
                Mac.builder().macId(4).tur(r2).beyazOyuncu(p3).siyahOyuncu(p4).sonuc("1-0").onayDurumu("ONAYLANDI").build(),
                Mac.builder().macId(5).tur(r3).beyazOyuncu(p4).siyahOyuncu(p1).sonuc("1-0").onayDurumu("BEKLEMEDE").build()
        );

        List<PuanTablosuRowResponse> standings = standingsService.calculateStandings(participants, matches);

        assertEquals(4, standings.size());

        // 1. sira: p1 (2.0 puan, BH 1.0, 2 beyaz, 0 siyah)
        assertEquals(1, standings.get(0).sira());
        assertEquals(1, standings.get(0).kullaniciId());
        assertEquals(2.0, standings.get(0).puan());
        assertEquals(1.0, standings.get(0).buchholz());
        assertEquals(2, standings.get(0).galibiyet());
        assertEquals(2, standings.get(0).beyazSayisi());
        assertEquals(0, standings.get(0).siyahSayisi());

        // 2. sira: p2 (1.0 puan, BH 3.0 -> p3 ile esit puanda ancak BH daha yuksek)
        assertEquals(2, standings.get(1).sira());
        assertEquals(2, standings.get(1).kullaniciId());
        assertEquals(1.0, standings.get(1).puan());
        assertEquals(3.0, standings.get(1).buchholz());
        assertEquals(1, standings.get(1).beyazSayisi());
        assertEquals(1, standings.get(1).siyahSayisi());

        // 3. sira: p3 (1.0 puan, BH 1.0)
        assertEquals(3, standings.get(2).sira());
        assertEquals(3, standings.get(2).kullaniciId());
        assertEquals(1.0, standings.get(2).puan());
        assertEquals(1.0, standings.get(2).buchholz());

        // 4. sira: p4 (0.0 puan, BH 3.0; onaysiz Tur 3 maci dahil edilmemeli)
        assertEquals(4, standings.get(3).sira());
        assertEquals(4, standings.get(3).kullaniciId());
        assertEquals(0.0, standings.get(3).puan());
        assertEquals(3.0, standings.get(3).buchholz());
        assertEquals(2, standings.get(3).oynananMac());
    }

    @Test
    void byeAddsOnePointWithoutCountingAsBoardColor() {
        Turnuva turnuva = Turnuva.builder().turnuvaId(1).turnuvaAdi("BAY Test").turnuvaTipi("ISVICRE").build();

        Kullanici p1 = user(1, "p1", "Oyuncu 1", 1800);
        Kullanici p2 = user(2, "p2", "Oyuncu 2", 1700);
        Kullanici p3 = user(3, "p3", "Oyuncu 3", 1600);

        List<TurnuvaKatilimci> participants = List.of(
                participant(turnuva, p1, 1800),
                participant(turnuva, p2, 1700),
                participant(turnuva, p3, 1600)
        );

        Tur r1 = Tur.builder().turId(1).turnuva(turnuva).turNo(1).durum("TAMAMLANDI").build();

        List<Mac> matches = List.of(
                Mac.builder().macId(1).tur(r1).beyazOyuncu(p1).siyahOyuncu(p2).sonuc("1/2-1/2").onayDurumu("ONAYLANDI").build(),
                Mac.builder().macId(2).tur(r1).beyazOyuncu(p3).siyahOyuncu(null).sonuc("1-0").onayDurumu("ONAYLANDI").build()
        );

        List<PuanTablosuRowResponse> standings = standingsService.calculateStandings(participants, matches);

        // p3 BAY ile 1.0 puan alir ve 1. siraya yerlesir; beyaz/siyah sayisi 0 kalir
        assertEquals(3, standings.get(0).kullaniciId());
        assertEquals(1.0, standings.get(0).puan());
        assertEquals(1, standings.get(0).baySayisi());
        assertEquals(0, standings.get(0).beyazSayisi());
        assertEquals(0, standings.get(0).siyahSayisi());
        assertEquals(0, standings.get(0).oynananMac());
    }

    private Kullanici user(int id, String username, String name, int elo) {
        return Kullanici.builder()
                .kullaniciId(id)
                .kullaniciAdi(username)
                .sifreHash("hash")
                .adSoyad(name)
                .rol("OYUNCU")
                .eloPuani(elo)
                .build();
    }

    private TurnuvaKatilimci participant(Turnuva t, Kullanici k, int seedElo) {
        return TurnuvaKatilimci.builder()
                .id(new TurnuvaKatilimciId(t.getTurnuvaId(), k.getKullaniciId()))
                .turnuva(t)
                .kullanici(k)
                .aktif(true)
                .baslangicElo(seedElo)
                .build();
    }
}
