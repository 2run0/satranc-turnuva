package com.zug.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TurnuvaCreateRequest(
        @NotBlank(message = "Turnuva adi bos olamaz.")
        @Size(max = 100, message = "Turnuva adi en fazla 100 karakter olabilir.")
        String turnuvaAdi,

        @NotBlank(message = "Turnuva tipi bos olamaz.")
        String turnuvaTipi,

        @NotNull(message = "Toplam tur sayisi belirtilmelidir.")
        @Min(value = 1, message = "Toplam tur sayisi en az 1 olmalidir.")
        Integer toplamTurSayisi
) {
}
