package com.zug.controller;

import com.zug.dto.TurnuvaCreateRequest;
import com.zug.dto.TurnuvaDetailResponse;
import com.zug.dto.TurnuvaStatusUpdateRequest;
import com.zug.dto.TurnuvaSummaryResponse;
import com.zug.service.TurnuvaService;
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
@RequestMapping("/api/tournaments")
@RequiredArgsConstructor
public class TurnuvaController {

    private final TurnuvaService turnuvaService;

    @GetMapping
    public ResponseEntity<List<TurnuvaSummaryResponse>> getAllTournaments() {
        return ResponseEntity.ok(turnuvaService.getAllTournaments());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TurnuvaDetailResponse> getTournamentById(@PathVariable Integer id) {
        return ResponseEntity.ok(turnuvaService.getTournamentById(id));
    }

    @PostMapping
    public ResponseEntity<TurnuvaDetailResponse> createTournament(
            @Valid @RequestBody TurnuvaCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(turnuvaService.createTournament(request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TurnuvaDetailResponse> updateTournamentStatus(
            @PathVariable Integer id,
            @Valid @RequestBody TurnuvaStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(turnuvaService.updateTournamentStatus(id, request));
    }
}
