package com.zug.controller;

import com.zug.dto.MasaCreateRequest;
import com.zug.dto.MasaResponse;
import com.zug.dto.SalonBolgesiCreateRequest;
import com.zug.dto.SalonBolgesiResponse;
import com.zug.service.SalonBolgesiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/zones")
@RequiredArgsConstructor
public class SalonBolgesiController {

    private final SalonBolgesiService bolgeService;

    @GetMapping
    public ResponseEntity<List<SalonBolgesiResponse>> getAllZones() {
        return ResponseEntity.ok(bolgeService.getAllZones());
    }

    @PostMapping
    public ResponseEntity<SalonBolgesiResponse> createZone(
            @Valid @RequestBody SalonBolgesiCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bolgeService.createZone(request));
    }

    @PostMapping("/{bolgeId}/boards")
    public ResponseEntity<MasaResponse> addBoardToZone(
            @PathVariable Integer bolgeId,
            @Valid @RequestBody(required = false) MasaCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bolgeService.addBoardToZone(bolgeId, request));
    }
}
