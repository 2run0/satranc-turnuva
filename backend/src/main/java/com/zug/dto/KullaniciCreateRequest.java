package com.zug.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KullaniciCreateRequest(
        @NotBlank(message = "Kullanici adi bos olamaz.")
        @Size(max = 30, message = "Kullanici adi en fazla 30 karakter olabilir.")
        String kullaniciAdi,

        @NotBlank(message = "Sifre bos olamaz.")
        @Size(min = 4, max = 100, message = "Sifre 4 ile 100 karakter arasinda olmalidir.")
        String sifre,

        @NotBlank(message = "Ad soyad bos olamaz.")
        @Size(max = 80, message = "Ad soyad en fazla 80 karakter olabilir.")
        String adSoyad,

        String rol,

        @Min(value = 0, message = "ELO puani negatif olamaz.")
        Integer eloPuani
) {
}
