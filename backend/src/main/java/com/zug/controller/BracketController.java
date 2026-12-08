package com.zug.controller;

import com.zug.dto.BracketResponse;
import com.zug.service.KnockoutBracketService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tournaments/{id}/bracket")
@RequiredArgsConstructor
public class BracketController {

    private final KnockoutBracketService knockoutBracketService;

    @PostMapping("/generate")
    public ResponseEntity<BracketResponse> generateBracket(@PathVariable Integer id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(knockoutBracketService.generateBracket(id));
    }

    @GetMapping
    public ResponseEntity<BracketResponse> getBracket(@PathVariable Integer id) {
        return ResponseEntity.ok(knockoutBracketService.getBracket(id));
    }
}
