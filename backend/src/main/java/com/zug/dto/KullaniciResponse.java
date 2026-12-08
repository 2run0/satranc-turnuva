package com.zug.dto;

public record KullaniciResponse(
        Integer kullaniciId,
        String kullaniciAdi,
        String adSoyad,
        String rol,
        Integer eloPuani
) {
}
