package com.zug.dto;

import java.time.LocalDateTime;
import java.util.List;

public record TurDetailResponse(
        Integer turId,
        Integer turnuvaId,
        Integer turNo,
        LocalDateTime baslangicTar,
        String durum,
        List<MacResponse> maclar
) {
}
