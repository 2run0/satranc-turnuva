package com.zug.dto;

import jakarta.validation.constraints.NotBlank;

public record TurnuvaStatusUpdateRequest(
        @NotBlank(message = "Durum alani bos olamaz.")
        String durum
) {
}
