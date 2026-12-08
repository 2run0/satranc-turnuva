package com.zug.dto;

import java.time.LocalDateTime;

public record TurSummaryResponse(
        Integer turId,
        Integer turnuvaId,
        Integer turNo,
        LocalDateTime baslangicTar,
        String durum,
        long toplamMac,
        long onaylananMac,
        long bekleyenMac,
        long itirazMac
) {
}
