package com.zug.dto;

import jakarta.validation.constraints.NotNull;

public record KatilimciStatusUpdateRequest(
        @NotNull(message = "Aktif durumu belirtilmelidir.")
        Boolean aktif
) {
}
