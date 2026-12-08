package com.zug.dto;

public record LoginResponse(
        Integer kullaniciId,
        String kullaniciAdi,
        String adSoyad,
        String rol,
        Integer eloPuani
) {
}
