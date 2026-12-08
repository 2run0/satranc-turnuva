package com.zug.controller;

import com.zug.dto.KatilimciAddRequest;
import com.zug.dto.KatilimciResponse;
import com.zug.dto.KatilimciStatusUpdateRequest;
import com.zug.service.TurnuvaKatilimciService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tournaments/{id}/players")
@RequiredArgsConstructor
public class TurnuvaKatilimciController {

    private final TurnuvaKatilimciService katilimciService;

    @GetMapping
    public ResponseEntity<List<KatilimciResponse>> getParticipants(@PathVariable Integer id) {
        return ResponseEntity.ok(katilimciService.getParticipants(id));
    }

    @PostMapping
    public ResponseEntity<KatilimciResponse> addParticipant(
            @PathVariable Integer id,
            @Valid @RequestBody KatilimciAddRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(katilimciService.addParticipant(id, request));
    }

    @PatchMapping("/{kullaniciId}")
    public ResponseEntity<KatilimciResponse> updateParticipantStatus(
            @PathVariable Integer id,
            @PathVariable Integer kullaniciId,
            @Valid @RequestBody KatilimciStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(katilimciService.updateParticipantStatus(id, kullaniciId, request));
    }
}
