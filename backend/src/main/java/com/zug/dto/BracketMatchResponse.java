package com.zug.dto;

public record BracketMatchResponse(
        Integer macId,
        Integer turId,
        Integer turNo,
        int macSirasi,
        Integer sonrakiMacId,
        String sonrakiMacRengi,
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
        Integer kazananId,
        String kazananAdSoyad,
        boolean bay
) {
}
