package com.zug.service;

import com.zug.dto.MacResponse;
import com.zug.dto.MacResultUpdateRequest;
import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.Masa;
import com.zug.entity.SalonBolgesi;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.exception.BusinessRuleException;
import com.zug.repository.KullaniciRepository;
import com.zug.repository.MacRepository;
import com.zug.repository.MasaRepository;
import com.zug.repository.TurRepository;
import com.zug.repository.TurnuvaKatilimciRepository;
import com.zug.repository.TurnuvaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnockoutMatchAdvancementTest {

    @Mock
    private TurnuvaRepository turnuvaRepository;
    @Mock
    private TurnuvaKatilimciRepository katilimciRepository;
    @Mock
    private TurRepository turRepository;
    @Mock
    private MacRepository macRepository;
    @Mock
    private MasaRepository masaRepository;
    @Mock
    private KullaniciRepository kullaniciRepository;

    private TurMacService turMacService;

    @BeforeEach
    void setUp() {
        StandingsService standingsService = new StandingsService(turnuvaRepository, katilimciRepository, macRepository);
        turMacService = new TurMacService(
                turnuvaRepository,
                katilimciRepository,
                turRepository,
                macRepository,
                masaRepository,
                kullaniciRepository,
                standingsService,
                new SwissPairingService(),
                new BoardAllocationService()
        );
    }

    @Test
    void approvingQuarterFinalsAdvancesWinnersToWhiteAndBlackSlotsAndAllocatesNextBoard() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(1)
                .turnuvaAdi("Eleme Test")
                .turnuvaTipi("ELEME")
                .toplamTurSayisi(2)
                .durum("DEVAM")
                .build();

        Tur qfRound = Tur.builder().turId(10).turnuva(turnuva).turNo(1).durum("OYNANIYOR").build();
        Tur finalRound = Tur.builder().turId(20).turnuva(turnuva).turNo(2).durum("BEKLEMEDE").build();

        SalonBolgesi bolge = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        Masa board1 = Masa.builder().masaId(1).bolge(bolge).masaNo(1).durum("DOLU").build();
        Masa board2 = Masa.builder().masaId(2).bolge(bolge).masaNo(2).durum("DOLU").build();

        Kullanici p1 = player(1, "Oyuncu 1", 2100);
        Kullanici p2 = player(2, "Oyuncu 2", 2000);
        Kullanici p3 = player(3, "Oyuncu 3", 1900);
        Kullanici p4 = player(4, "Oyuncu 4", 1800);
        Kullanici referee = Kullanici.builder()
                .kullaniciId(99).kullaniciAdi("hakem").sifreHash("h").adSoyad("Bas Hakem").rol("BAS_HAKEM").eloPuani(1800).build();

        Mac finalMatch = Mac.builder()
                .macId(100)
                .tur(finalRound)
                .masa(null)
                .beyazOyuncu(null)
                .siyahOyuncu(null)
                .onayDurumu("BEKLEMEDE")
                .build();

        Mac sf1 = Mac.builder()
                .macId(101)
                .tur(qfRound)
                .masa(board1)
                .beyazOyuncu(p1)
                .siyahOyuncu(p4)
                .onayDurumu("BEKLEMEDE")
                .sonrakiMac(finalMatch)
                .sonrakiMacRengi("BEYAZ")
                .build();

        Mac sf2 = Mac.builder()
                .macId(102)
                .tur(qfRound)
                .masa(board2)
                .beyazOyuncu(p2)
                .siyahOyuncu(p3)
                .onayDurumu("BEKLEMEDE")
                .sonrakiMac(finalMatch)
                .sonrakiMacRengi("SIYAH")
                .build();

        when(kullaniciRepository.findById(99)).thenReturn(Optional.of(referee));
        when(macRepository.saveAndFlush(any(Mac.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. mac (sf1): p1 (1-0) kazanir -> Final BEYAZ slotuna ilerler, board1 MUSAIT olur
        when(macRepository.findByIdWithDetails(101)).thenReturn(Optional.of(sf1));
        when(macRepository.countByTurTurIdAndOnayDurumuNot(10, "ONAYLANDI")).thenReturn(1L);

        MacResponse sf1Res = turMacService.updateMatchResult(101, new MacResultUpdateRequest("1-0", "ONAYLANDI", 99));
        assertEquals("ONAYLANDI", sf1Res.onayDurumu());
        assertEquals(p1, finalMatch.getBeyazOyuncu(), "Kazanan p1 Final BEYAZ slotuna yerlesmelidir.");
        assertNull(finalMatch.getSiyahOyuncu());
        assertNull(finalMatch.getMasa(), "Iki oyuncu da dolmadan ust tur macina masa atanmamalidir.");
        assertEquals("MUSAIT", board1.getDurum());
        assertEquals("BEKLEMEDE", finalRound.getDurum());

        // 2. mac (sf2): p3 (0-1) kazanir -> Final SIYAH slotuna ilerler, Final hazir olur, board1 atanir ve Final turu OYNANIYOR olur
        when(macRepository.findByIdWithDetails(102)).thenReturn(Optional.of(sf2));
        when(masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc()).thenReturn(List.of(board1, board2));
        when(macRepository.countByTurTurIdAndOnayDurumuNot(10, "ONAYLANDI")).thenReturn(0L);

        turMacService.updateMatchResult(102, new MacResultUpdateRequest("0-1", "ONAYLANDI", 99));
        assertEquals(p3, finalMatch.getSiyahOyuncu(), "Kazanan p3 Final SIYAH slotuna yerlesmelidir.");
        assertNotNull(finalMatch.getMasa(), "Iki oyuncu da dolunca ust tur macina musait masa atanmalidir.");
        assertEquals(1, finalMatch.getMasa().getMasaId());
        assertEquals("DOLU", board1.getDurum());
        assertEquals("MUSAIT", board2.getDurum());
        assertEquals("TAMAMLANDI", qfRound.getDurum());
        assertEquals("OYNANIYOR", finalRound.getDurum());
        assertEquals("DEVAM", turnuva.getDurum());

        // 3. Final maci onaylaninca turnuva BITTI olmali
        when(macRepository.findByIdWithDetails(100)).thenReturn(Optional.of(finalMatch));
        when(macRepository.countByTurTurIdAndOnayDurumuNot(20, "ONAYLANDI")).thenReturn(0L);

        MacResponse finalRes = turMacService.updateMatchResult(100, new MacResultUpdateRequest("1-0", "ONAYLANDI", 99));
        assertEquals("1-0", finalRes.sonuc());
        assertEquals("ONAYLANDI", finalRes.onayDurumu());
        assertEquals("MUSAIT", board1.getDurum());
        assertEquals("TAMAMLANDI", finalRound.getDurum());
        assertEquals("BITTI", turnuva.getDurum(), "Final maci onaylandiginda turnuva BITTI durumuna gecmelidir.");
    }

    @Test
    void knockoutMatch_rejectsDrawResultWithBusinessRuleException() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(2)
                .turnuvaAdi("Eleme Beraberlik Reddi")
                .turnuvaTipi("ELEME")
                .toplamTurSayisi(2)
                .durum("DEVAM")
                .build();
        Tur tur = Tur.builder().turId(11).turnuva(turnuva).turNo(1).durum("OYNANIYOR").build();
        Mac mac = Mac.builder()
                .macId(201)
                .tur(tur)
                .beyazOyuncu(player(1, "Oyuncu 1", 2000))
                .siyahOyuncu(player(2, "Oyuncu 2", 1900))
                .onayDurumu("BEKLEMEDE")
                .build();

        when(macRepository.findByIdWithDetails(201)).thenReturn(Optional.of(mac));

        assertThrows(
                BusinessRuleException.class,
                () -> turMacService.updateMatchResult(201, new MacResultUpdateRequest("1/2-1/2", "ONAYLANDI", null)),
                "ELEME macinda 1/2-1/2 sonucu 400 BusinessRuleException ile reddedilmelidir."
        );
    }

    private Kullanici player(int id, String name, int elo) {
        return Kullanici.builder()
                .kullaniciId(id)
                .kullaniciAdi("p" + id)
                .sifreHash("hash")
                .adSoyad(name)
                .rol("OYUNCU")
                .eloPuani(elo)
                .build();
    }
}
