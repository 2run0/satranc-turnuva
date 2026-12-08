package com.zug.dto;

public record TurnuvaSummaryResponse(
        Integer turnuvaId,
        String turnuvaAdi,
        String turnuvaTipi,
        Integer toplamTurSayisi,
        String durum,
        long katilimciSayisi,
        long aktifKatilimciSayisi,
        Integer mevcutTurNo
) {
}
