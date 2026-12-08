package com.zug.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SalonBolgesiCreateRequest(
        @NotBlank(message = "Bolge adi bos olamaz.")
        @Size(max = 50, message = "Bolge adi en fazla 50 karakter olabilir.")
        String bolgeAdi,

        @Size(max = 200, message = "Aciklama en fazla 200 karakter olabilir.")
        String aciklama,

        @Min(value = 0, message = "Masa sayisi negatif olamaz.")
        @Max(value = 200, message = "Tek seferde en fazla 200 masa eklenebilir.")
        Integer masaSayisi
) {
}
