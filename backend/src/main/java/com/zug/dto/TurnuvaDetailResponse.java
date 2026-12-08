package com.zug.dto;

public record TurnuvaDetailResponse(
        Integer turnuvaId,
        String turnuvaAdi,
        String turnuvaTipi,
        Integer toplamTurSayisi,
        String durum,
        long toplamKatilimciSayisi,
        long aktifKatilimciSayisi,
        long olusturulanTurSayisi,
        Integer mevcutTurNo,
        long toplamMasaSayisi,
        long musaitMasaSayisi,
        long doluMasaSayisi,
        long bakimdaMasaSayisi
) {
}
