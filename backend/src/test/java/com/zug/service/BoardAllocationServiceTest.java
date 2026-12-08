package com.zug.service;

import com.zug.entity.Masa;
import com.zug.entity.SalonBolgesi;
import com.zug.exception.BusinessRuleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoardAllocationServiceTest {

    private BoardAllocationService boardAllocationService;

    @BeforeEach
    void setUp() {
        boardAllocationService = new BoardAllocationService();
    }

    @Test
    void allocatesAvailableBoardsInBolgeIdAndMasaNoAscendingOrder() {
        SalonBolgesi bolgeA = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        SalonBolgesi bolgeB = SalonBolgesi.builder().bolgeId(2).bolgeAdi("B Bolgesi").build();

        // Karisik sirada ve farkli durumlarda masalar
        List<Masa> boards = List.of(
                Masa.builder().masaId(22).bolge(bolgeB).masaNo(2).durum("MUSAIT").build(),
                Masa.builder().masaId(13).bolge(bolgeA).masaNo(3).durum("MUSAIT").build(),
                Masa.builder().masaId(12).bolge(bolgeA).masaNo(2).durum("DOLU").build(),
                Masa.builder().masaId(21).bolge(bolgeB).masaNo(1).durum("MUSAIT").build(),
                Masa.builder().masaId(11).bolge(bolgeA).masaNo(1).durum("MUSAIT").build(),
                Masa.builder().masaId(14).bolge(bolgeA).masaNo(4).durum("BAKIMDA").build()
        );

        List<Masa> allocated = boardAllocationService.allocateBoards(3, boards);

        assertEquals(3, allocated.size());
        assertEquals(11, allocated.get(0).getMasaId(), "1. mac A-1 masasina atanmalidir.");
        assertEquals(13, allocated.get(1).getMasaId(), "2. mac A-2 DOLU oldugu icin A-3 masasina atanmalidir.");
        assertEquals(21, allocated.get(2).getMasaId(), "3. mac A-4 BAKIMDA oldugu icin B-1 masasina atanmalidir.");
    }

    @Test
    void throwsBusinessRuleExceptionWhenInsufficientAvailableBoards() {
        SalonBolgesi bolgeA = SalonBolgesi.builder().bolgeId(1).bolgeAdi("A Bolgesi").build();
        List<Masa> boards = List.of(
                Masa.builder().masaId(1).bolge(bolgeA).masaNo(1).durum("MUSAIT").build(),
                Masa.builder().masaId(2).bolge(bolgeA).masaNo(2).durum("DOLU").build()
        );

        assertThrows(
                BusinessRuleException.class,
                () -> boardAllocationService.allocateBoards(2, boards),
                "Yetersiz musait masa durumunda BusinessRuleException firlatilmalidir."
        );
    }
}
