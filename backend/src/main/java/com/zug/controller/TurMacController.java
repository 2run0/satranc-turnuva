package com.zug.controller;

import com.zug.dto.MacResponse;
import com.zug.dto.MacResultUpdateRequest;
import com.zug.dto.TurDetailResponse;
import com.zug.dto.TurSummaryResponse;
import com.zug.service.TurMacService;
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
@RequestMapping("/api")
@RequiredArgsConstructor
public class TurMacController {

    private final TurMacService turMacService;

    @PostMapping("/tournaments/{id}/rounds/next")
    public ResponseEntity<TurDetailResponse> startNextRound(@PathVariable Integer id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(turMacService.startNextRound(id));
    }

    @GetMapping("/tournaments/{id}/rounds")
    public ResponseEntity<List<TurSummaryResponse>> getRounds(@PathVariable Integer id) {
        return ResponseEntity.ok(turMacService.getRounds(id));
    }

    @GetMapping("/tournaments/{id}/rounds/{turNo}/matches")
    public ResponseEntity<List<MacResponse>> getRoundMatches(
            @PathVariable Integer id,
            @PathVariable Integer turNo
    ) {
        return ResponseEntity.ok(turMacService.getRoundMatches(id, turNo));
    }

    @GetMapping("/tournaments/{id}/matches/pending")
    public ResponseEntity<List<MacResponse>> getPendingMatches(@PathVariable Integer id) {
        return ResponseEntity.ok(turMacService.getPendingMatches(id));
    }

    @PatchMapping("/matches/{macId}/result")
    public ResponseEntity<MacResponse> updateMatchResult(
            @PathVariable Integer macId,
            @RequestBody MacResultUpdateRequest request
    ) {
        return ResponseEntity.ok(turMacService.updateMatchResult(macId, request));
    }
}
