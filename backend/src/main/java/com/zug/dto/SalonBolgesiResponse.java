package com.zug.dto;

import java.util.List;

public record SalonBolgesiResponse(
        Integer bolgeId,
        String bolgeAdi,
        String aciklama,
        int toplamMasa,
        int musaitMasa,
        int doluMasa,
        int bakimdaMasa,
        List<MasaResponse> masalar
) {
}
