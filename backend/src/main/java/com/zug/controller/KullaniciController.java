package com.zug.controller;

import com.zug.dto.KullaniciCreateRequest;
import com.zug.dto.KullaniciResponse;
import com.zug.service.KullaniciService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/players")
@RequiredArgsConstructor
public class KullaniciController {

    private final KullaniciService kullaniciService;

    @GetMapping
    public ResponseEntity<List<KullaniciResponse>> getUsers(
            @RequestParam(required = false) String rol
    ) {
        return ResponseEntity.ok(kullaniciService.getUsers(rol));
    }

    @PostMapping
    public ResponseEntity<KullaniciResponse> createUser(
            @Valid @RequestBody KullaniciCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(kullaniciService.createUser(request));
    }
}
