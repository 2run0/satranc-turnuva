package com.zug.controller;

import com.zug.dto.LoginRequest;
import com.zug.dto.LoginResponse;
import com.zug.entity.Kullanici;
import com.zug.exception.UnauthorizedException;
import com.zug.repository.KullaniciRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String SEED_HASH_PREFIX = "$2a$10$zugSeedPlaceholderHash";
    private static final Set<String> SEED_DEMO_PASSWORDS = Set.of("1234", "zug123");

    private final KullaniciRepository kullaniciRepository;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        String username = request.kullaniciAdi().trim();
        String password = request.sifre();

        Kullanici user = kullaniciRepository.findByKullaniciAdiIgnoreCase(username)
                .orElseThrow(() -> new UnauthorizedException("Kullanici adi veya sifre hatali."));

        if (!isPasswordValid(password, user.getSifreHash())) {
            throw new UnauthorizedException("Kullanici adi veya sifre hatali.");
        }

        return ResponseEntity.ok(new LoginResponse(
                user.getKullaniciId(),
                user.getKullaniciAdi(),
                user.getAdSoyad(),
                user.getRol(),
                user.getEloPuani()
        ));
    }

    private boolean isPasswordValid(String rawPassword, String storedHash) {
        if (storedHash == null || rawPassword == null) {
            return false;
        }
        if (storedHash.equals(rawPassword)) {
            return true;
        }
        // 02_seed.sql demo hesaplari icin yer tutucu BCrypt hash'leri ile kolay giris destegi
        return storedHash.startsWith(SEED_HASH_PREFIX) && SEED_DEMO_PASSWORDS.contains(rawPassword);
    }
}
