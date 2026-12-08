package com.zug.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record KatilimciAddRequest(
        @NotNull(message = "Kullanici ID zorunludur.")
        Integer kullaniciId,

        @Min(value = 0, message = "Baslangic ELO negatif olamaz.")
        Integer baslangicElo
) {
}
