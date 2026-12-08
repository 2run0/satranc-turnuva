package com.zug.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Kullanici adi bos olamaz.")
        String kullaniciAdi,

        @NotBlank(message = "Sifre bos olamaz.")
        String sifre
) {
}
