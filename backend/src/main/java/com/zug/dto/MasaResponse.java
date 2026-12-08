package com.zug.dto;

public record MasaResponse(
        Integer masaId,
        Integer bolgeId,
        String bolgeAdi,
        Integer masaNo,
        String durum
) {
}
