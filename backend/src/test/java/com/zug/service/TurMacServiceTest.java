package com.zug.service;

import com.zug.dto.MacResponse;
import com.zug.dto.MacResultUpdateRequest;
import com.zug.dto.TurDetailResponse;
import com.zug.entity.Kullanici;
import com.zug.entity.Mac;
import com.zug.entity.Masa;
import com.zug.entity.SalonBolgesi;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.entity.TurnuvaKatilimciId;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurMacServiceTest {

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
        SwissPairingService swissPairingService = new SwissPairingService();
        BoardAllocationService boardAllocationService = new BoardAllocationService();
        turMacService = new TurMacService(
                turnuvaRepository,
                katilimciRepository,
                turRepository,
                macRepository,
                masaRepository,
                kullaniciRepository,
                standingsService,
                swissPairingService,
                boardAllocationService
        );
    }

    @Test
    void startNextRound_assignsTopMatchToBoardOneAndMarksBoardsOccupied() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(1)
                .turnuvaAdi("ZUG Swiss")
                .turnuvaTipi("ISVICRE")
                .toplamTurSayisi(3)
                .durum("HAZIRLIK")
                .build();

        Kullanici p1 = player(1, "p1", "Oyuncu 1", 2100);
        Kullanici p2 = player(2, "p2", "Oyuncu 2", 2000);
        Kullanici p3 = player(3, "p3", "Oyuncu 3", 1900);
        Kullanici p4 = player(4, "p4", "Oyuncu 4", 1800);

        List<TurnuvaKatilimci> participants = List.of(
                participant(turnuva, p1, 2100),
                participant(turnuva, p2, 2000),
                participant(turnuva, p3, 1900),
                participant(turnuva, p4, 1800)
        );

        SalonBolgesi bolgeA = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        Masa board1 = Masa.builder().masaId(101).bolge(bolgeA).masaNo(1).durum("MUSAIT").build();
        Masa board2 = Masa.builder().masaId(102).bolge(bolgeA).masaNo(2).durum("MUSAIT").build();

        when(turnuvaRepository.findById(1)).thenReturn(Optional.of(turnuva));
        when(turRepository.findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(1)).thenReturn(Optional.empty());
        when(katilimciRepository.findByTurnuvaIdWithKullanici(1)).thenReturn(participants);
        when(macRepository.findByTurnuvaIdWithDetails(1)).thenReturn(List.of());
        when(masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc()).thenReturn(List.of(board1, board2));
        when(turRepository.save(any(Tur.class))).thenAnswer(inv -> {
            Tur t = inv.getArgument(0);
            t.setTurId(10);
            return t;
        });
        when(macRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> {
            List<Mac> list = inv.getArgument(0);
            int id = 1;
            for (Mac m : list) {
                m.setMacId(id++);
            }
            return list;
        });

        TurDetailResponse response = turMacService.startNextRound(1);

        assertEquals(1, response.turNo());
        assertEquals("OYNANIYOR", response.durum());
        assertEquals("DEVAM", turnuva.getDurum());
        assertEquals(2, response.maclar().size());

        // En yuksek ortalamali mac (2100 vs 1900) 1. masaya atanmali
        MacResponse firstBoardMatch = response.maclar().get(0);
        assertEquals(101, firstBoardMatch.masaId());
        assertEquals(1, firstBoardMatch.masaNo());
        assertEquals(1, firstBoardMatch.beyazOyuncuId());
        assertEquals(3, firstBoardMatch.siyahOyuncuId());

        // Atanan masalar DOLU durumuna cekilmeli
        assertEquals("DOLU", board1.getDurum());
        assertEquals("DOLU", board2.getDurum());
        verify(masaRepository).saveAll(anyList());
    }

    @Test
    void startNextRound_rejectsNonSwissOrUnfinishedPreviousRound() {
        Turnuva eleme = Turnuva.builder().turnuvaId(2).turnuvaTipi("ELEME").toplamTurSayisi(3).durum("HAZIRLIK").build();
        when(turnuvaRepository.findById(2)).thenReturn(Optional.of(eleme));
        assertThrows(BusinessRuleException.class, () -> turMacService.startNextRound(2));

        Turnuva swiss = Turnuva.builder().turnuvaId(3).turnuvaTipi("ISVICRE").toplamTurSayisi(3).durum("DEVAM").build();
        Tur ongoingRound = Tur.builder().turId(30).turnuva(swiss).turNo(1).durum("OYNANIYOR").build();
        when(turnuvaRepository.findById(3)).thenReturn(Optional.of(swiss));
        when(turRepository.findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(3)).thenReturn(Optional.of(ongoingRound));
        when(macRepository.countByTurTurIdAndOnayDurumuNot(30, "ONAYLANDI")).thenReturn(1L);

        assertThrows(ConflictException.class, () -> turMacService.startNextRound(3));
    }

    @Test
    void updateMatchResult_approvingLastMatchOfFinalRoundFreesBoardAndFinishesTournament() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(1)
                .turnuvaAdi("Final Tur Test")
                .turnuvaTipi("ISVICRE")
                .toplamTurSayisi(2)
                .durum("DEVAM")
                .build();
        Tur finalRound = Tur.builder().turId(20).turnuva(turnuva).turNo(2).durum("OYNANIYOR").build();
        SalonBolgesi bolge = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        Masa board = Masa.builder().masaId(5).bolge(bolge).masaNo(1).durum("DOLU").build();
        Kullanici white = player(1, "p1", "Oyuncu 1", 2000);
        Kullanici black = player(2, "p2", "Oyuncu 2", 1900);
        Kullanici referee = Kullanici.builder()
                .kullaniciId(99)
                .kullaniciAdi("hakem")
                .sifreHash("hash")
                .adSoyad("Bas Hakem")
                .rol("BAS_HAKEM")
                .eloPuani(1800)
                .build();

        Mac mac = Mac.builder()
                .macId(50)
                .tur(finalRound)
                .masa(board)
                .beyazOyuncu(white)
                .siyahOyuncu(black)
                .onayDurumu("BEKLEMEDE")
                .build();

        when(macRepository.findByIdWithDetails(50)).thenReturn(Optional.of(mac));
        when(kullaniciRepository.findById(99)).thenReturn(Optional.of(referee));
        when(macRepository.saveAndFlush(any(Mac.class))).thenAnswer(inv -> inv.getArgument(0));
        when(macRepository.countByTurTurIdAndOnayDurumuNot(20, "ONAYLANDI")).thenReturn(0L);

        MacResponse updated = turMacService.updateMatchResult(
                50,
                new MacResultUpdateRequest("1-0", "ONAYLANDI", 99)
        );

        assertEquals("1-0", updated.sonuc());
        assertEquals("ONAYLANDI", updated.onayDurumu());
        assertEquals(99, updated.onaylayanId());
        assertEquals("MUSAIT", board.getDurum(), "Onaylanan macin masasi MUSAIT olmalidir.");
        assertEquals("TAMAMLANDI", finalRound.getDurum(), "Tum maclar onaylaninca tur TAMAMLANDI olmalidir.");
        assertEquals("BITTI", turnuva.getDurum(), "Son tur tamamlaninca turnuva BITTI olmalidir.");
    }

    private Kullanici player(int id, String username, String name, int elo) {
        return Kullanici.builder()
                .kullaniciId(id)
                .kullaniciAdi(username)
                .sifreHash("hash")
                .adSoyad(name)
                .rol("OYUNCU")
                .eloPuani(elo)
                .build();
    }

    private TurnuvaKatilimci participant(Turnuva t, Kullanici k, int elo) {
        return TurnuvaKatilimci.builder()
                .id(new TurnuvaKatilimciId(t.getTurnuvaId(), k.getKullaniciId()))
                .turnuva(t)
                .kullanici(k)
                .aktif(true)
                .baslangicElo(elo)
                .build();
    }
}
