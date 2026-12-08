package com.zug.dto;

import java.util.List;

public record BracketRoundResponse(
        Integer turId,
        Integer turNo,
        String turEtiketi,
        String durum,
        List<BracketMatchResponse> maclar
) {
}
