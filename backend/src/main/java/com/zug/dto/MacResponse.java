package com.zug.dto;

public record MacResponse(
        Integer macId,
        Integer turId,
        Integer turNo,
        Integer masaId,
        Integer bolgeId,
        String bolgeAdi,
        Integer masaNo,
        Integer beyazOyuncuId,
        String beyazOyuncuAdSoyad,
        Integer beyazOyuncuElo,
        Integer siyahOyuncuId,
        String siyahOyuncuAdSoyad,
        Integer siyahOyuncuElo,
        String sonuc,
        String onayDurumu,
        Integer onaylayanId,
        String onaylayanAdSoyad,
        boolean bay
) {
}
