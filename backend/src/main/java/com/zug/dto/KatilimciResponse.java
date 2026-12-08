package com.zug.dto;

public record KatilimciResponse(
        Integer turnuvaId,
        Integer kullaniciId,
        String kullaniciAdi,
        String adSoyad,
        Integer guncelElo,
        Integer baslangicElo,
        Boolean aktif
) {
}
