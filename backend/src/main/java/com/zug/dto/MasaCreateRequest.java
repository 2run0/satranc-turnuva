package com.zug.dto;

import jakarta.validation.constraints.Min;

public record MasaCreateRequest(
        @Min(value = 1, message = "Masa numarasi en az 1 olmalidir.")
        Integer masaNo,

        String durum
) {
}
