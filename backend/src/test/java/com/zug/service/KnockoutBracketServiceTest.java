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
import com.zug.entity.TurnuvaKatilimciId;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnockoutBracketServiceTest {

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

    private KnockoutBracketService knockoutBracketService;

    @BeforeEach
    void setUp() {
        knockoutBracketService = new KnockoutBracketService(
                turnuvaRepository,
                katilimciRepository,
                turRepository,
                macRepository,
                masaRepository,
                new BoardAllocationService()
        );
    }

    @Test
    void eightPlayerBracket_createsThreeRoundsSevenMatchesWithStandardSeedingAndLinks() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(10)
                .turnuvaAdi("8 Oyunculu Eleme")
                .turnuvaTipi("ELEME")
                .toplamTurSayisi(3)
                .durum("HAZIRLIK")
                .build();

        List<TurnuvaKatilimci> participants = createParticipants(turnuva, 8);
        List<Masa> boards = createAvailableBoards(4);

        stubBracketSaveRepositories(turnuva, participants, boards);

        BracketResponse bracket = knockoutBracketService.generateBracket(10);

        assertEquals(8, bracket.agacBoyutu());
        assertEquals(3, bracket.toplamTurSayisi());
        assertEquals("DEVAM", bracket.durum());
        assertEquals(3, bracket.turlar().size());

        BracketRoundResponse qf = bracket.turlar().get(0);
        BracketRoundResponse sf = bracket.turlar().get(1);
        BracketRoundResponse fin = bracket.turlar().get(2);

        assertEquals("Çeyrek Final", qf.turEtiketi());
        assertEquals("OYNANIYOR", qf.durum());
        assertEquals(4, qf.maclar().size());

        assertEquals("Yarı Final", sf.turEtiketi());
        assertEquals("BEKLEMEDE", sf.durum());
        assertEquals(2, sf.maclar().size());

        assertEquals("Final", fin.turEtiketi());
        assertEquals("BEKLEMEDE", fin.durum());
        assertEquals(1, fin.maclar().size());

        int totalMatches = qf.maclar().size() + sf.maclar().size() + fin.maclar().size();
        assertEquals(7, totalMatches, "8'lik eleme agacinda toplam 7 mac olmalidir.");

        // Standart seribasi eslesmeleri: 1-8, 4-5, 2-7, 3-6
        assertMatchPlayers(qf.maclar().get(0), 1, 8);
        assertMatchPlayers(qf.maclar().get(1), 4, 5);
        assertMatchPlayers(qf.maclar().get(2), 2, 7);
        assertMatchPlayers(qf.maclar().get(3), 3, 6);

        // sonrakiMacId ve sonrakiMacRengi baglantilari
        Integer sf1Id = sf.maclar().get(0).macId();
        Integer sf2Id = sf.maclar().get(1).macId();
        Integer finalId = fin.maclar().get(0).macId();

        assertEquals(sf1Id, qf.maclar().get(0).sonrakiMacId());
        assertEquals("BEYAZ", qf.maclar().get(0).sonrakiMacRengi());
        assertEquals(sf1Id, qf.maclar().get(1).sonrakiMacId());
        assertEquals("SIYAH", qf.maclar().get(1).sonrakiMacRengi());

        assertEquals(sf2Id, qf.maclar().get(2).sonrakiMacId());
        assertEquals("BEYAZ", qf.maclar().get(2).sonrakiMacRengi());
        assertEquals(sf2Id, qf.maclar().get(3).sonrakiMacId());
        assertEquals("SIYAH", qf.maclar().get(3).sonrakiMacRengi());

        assertEquals(finalId, sf.maclar().get(0).sonrakiMacId());
        assertEquals("BEYAZ", sf.maclar().get(0).sonrakiMacRengi());
        assertEquals(finalId, sf.maclar().get(1).sonrakiMacId());
        assertEquals("SIYAH", sf.maclar().get(1).sonrakiMacRengi());

        assertNull(fin.maclar().get(0).sonrakiMacId());
        assertNull(fin.maclar().get(0).sonrakiMacRengi());

        // 1. turdaki 4 maca masalar atanip DOLU yapilmali
        for (int i = 0; i < 4; i++) {
            assertFalse(qf.maclar().get(i).bay());
            assertEquals(i + 1, qf.maclar().get(i).masaNo());
            assertEquals("DOLU", boards.get(i).getDurum());
        }
    }

    @Test
    void sixPlayerBracket_createsTwoRoundOneByesAndAdvancesTopTwoSeedsToRoundTwo() {
        Turnuva turnuva = Turnuva.builder()
                .turnuvaId(20)
                .turnuvaAdi("6 Oyunculu Eleme")
                .turnuvaTipi("ELEME")
                .toplamTurSayisi(3)
                .durum("HAZIRLIK")
                .build();

        List<TurnuvaKatilimci> participants = createParticipants(turnuva, 6);
        List<Masa> boards = createAvailableBoards(4);

        stubBracketSaveRepositories(turnuva, participants, boards);

        BracketResponse bracket = knockoutBracketService.generateBracket(20);

        assertEquals(8, bracket.agacBoyutu());
        assertEquals(3, bracket.turlar().size());

        BracketRoundResponse qf = bracket.turlar().get(0);
        BracketRoundResponse sf = bracket.turlar().get(1);

        // QF-1: Seed 1 BAY (8 > 6) -> SF-1 BEYAZ
        BracketMatchResponse qf1 = qf.maclar().get(0);
        assertTrue(qf1.bay());
        assertEquals(1, qf1.beyazOyuncuId());
        assertNull(qf1.siyahOyuncuId());
        assertNull(qf1.masaId());
        assertEquals("1-0", qf1.sonuc());
        assertEquals("ONAYLANDI", qf1.onayDurumu());

        // QF-2: Seed 4 vs Seed 5 (gercek mac) -> 1. masa
        BracketMatchResponse qf2 = qf.maclar().get(1);
        assertFalse(qf2.bay());
        assertMatchPlayers(qf2, 4, 5);
        assertEquals(1, qf2.masaNo());
        assertEquals("BEKLEMEDE", qf2.onayDurumu());

        // QF-3: Seed 2 BAY (7 > 6) -> SF-2 BEYAZ
        BracketMatchResponse qf3 = qf.maclar().get(2);
        assertTrue(qf3.bay());
        assertEquals(2, qf3.beyazOyuncuId());
        assertNull(qf3.siyahOyuncuId());
        assertNull(qf3.masaId());
        assertEquals("1-0", qf3.sonuc());
        assertEquals("ONAYLANDI", qf3.onayDurumu());

        // QF-4: Seed 3 vs Seed 6 (gercek mac) -> 2. masa
        BracketMatchResponse qf4 = qf.maclar().get(3);
        assertFalse(qf4.bay());
        assertMatchPlayers(qf4, 3, 6);
        assertEquals(2, qf4.masaNo());
        assertEquals("BEKLEMEDE", qf4.onayDurumu());

        // 2. tura ust seribaslarinin otomatik yerlestigini dogrula
        assertEquals(1, sf.maclar().get(0).beyazOyuncuId(), "1 numarali seribasi SF-1 BEYAZ slotuna yerlesmelidir.");
        assertNull(sf.maclar().get(0).siyahOyuncuId());
        assertEquals(2, sf.maclar().get(1).beyazOyuncuId(), "2 numarali seribasi SF-2 BEYAZ slotuna yerlesmelidir.");
        assertNull(sf.maclar().get(1).siyahOyuncuId());

        // Sadece 2 gercek mac icin ilk 2 masa DOLU, diger 2 masa MUSAIT kalmali
        assertEquals("DOLU", boards.get(0).getDurum());
        assertEquals("DOLU", boards.get(1).getDurum());
        assertEquals("MUSAIT", boards.get(2).getDurum());
        assertEquals("MUSAIT", boards.get(3).getDurum());
    }

    @Test
    void generateBracket_rejectsNonKnockoutOrAlreadyStartedTournament() {
        Turnuva swiss = Turnuva.builder().turnuvaId(30).turnuvaTipi("ISVICRE").durum("HAZIRLIK").build();
        when(turnuvaRepository.findById(30)).thenReturn(Optional.of(swiss));
        assertThrows(BusinessRuleException.class, () -> knockoutBracketService.generateBracket(30));

        Turnuva alreadyLive = Turnuva.builder().turnuvaId(31).turnuvaTipi("ELEME").durum("DEVAM").build();
        when(turnuvaRepository.findById(31)).thenReturn(Optional.of(alreadyLive));
        assertThrows(ConflictException.class, () -> knockoutBracketService.generateBracket(31));
    }

    private void stubBracketSaveRepositories(
            Turnuva turnuva,
            List<TurnuvaKatilimci> participants,
            List<Masa> boards
    ) {
        AtomicInteger turIdSeq = new AtomicInteger(100);
        AtomicInteger macIdSeq = new AtomicInteger(1000);

        when(turnuvaRepository.findById(turnuva.getTurnuvaId())).thenReturn(Optional.of(turnuva));
        when(turRepository.countByTurnuvaTurnuvaId(turnuva.getTurnuvaId())).thenReturn(0L);
        when(katilimciRepository.findByTurnuvaIdWithKullanici(turnuva.getTurnuvaId())).thenReturn(participants);
        when(masaRepository.findAvailableBoardsOrderByBolgeIdAscMasaNoAsc()).thenReturn(boards);

        when(turRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> {
            List<Tur> list = inv.getArgument(0);
            for (Tur t : list) {
                t.setTurId(turIdSeq.getAndIncrement());
            }
            return list;
        });

        when(macRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> {
            List<Mac> list = inv.getArgument(0);
            for (Mac m : list) {
                if (m.getMacId() == null) {
                    m.setMacId(macIdSeq.getAndIncrement());
                }
            }
            return list;
        });
    }

    private void assertMatchPlayers(BracketMatchResponse match, int expectedWhiteId, int expectedBlackId) {
        assertNotNull(match);
        assertEquals(expectedWhiteId, match.beyazOyuncuId());
        assertEquals(expectedBlackId, match.siyahOyuncuId());
    }

    private List<TurnuvaKatilimci> createParticipants(Turnuva turnuva, int count) {
        List<TurnuvaKatilimci> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            int elo = 2200 - (i * 50);
            Kullanici user = Kullanici.builder()
                    .kullaniciId(i)
                    .kullaniciAdi("seed" + i)
                    .sifreHash("hash")
                    .adSoyad("Seribasi " + i)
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

    private List<Masa> createAvailableBoards(int count) {
        SalonBolgesi bolge = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        List<Masa> boards = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            boards.add(Masa.builder().masaId(i).bolge(bolge).masaNo(i).durum("MUSAIT").build());
        }
        return boards;
    }
}
