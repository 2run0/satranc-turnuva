package com.zug.controller;

import com.zug.dto.PuanTablosuRowResponse;
import com.zug.service.StandingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tournaments/{id}/standings")
@RequiredArgsConstructor
public class PuanTablosuController {

    private final StandingsService standingsService;

    @GetMapping
    public ResponseEntity<List<PuanTablosuRowResponse>> getStandings(@PathVariable Integer id) {
        return ResponseEntity.ok(standingsService.getStandings(id));
    }
}
