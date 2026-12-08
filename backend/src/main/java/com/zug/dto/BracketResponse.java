package com.zug.dto;

import java.util.List;

public record BracketResponse(
        Integer turnuvaId,
        String turnuvaAdi,
        String turnuvaTipi,
        String durum,
        int toplamTurSayisi,
        int agacBoyutu,
        Integer sampiyonId,
        String sampiyonAdSoyad,
        List<BracketRoundResponse> turlar
) {
}
