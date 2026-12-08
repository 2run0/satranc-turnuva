package com.zug.service;

import com.zug.dto.KullaniciCreateRequest;
import com.zug.dto.KullaniciResponse;
import com.zug.entity.Kullanici;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
import com.zug.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class KullaniciService {

    private static final Set<String> VALID_ROLES = Set.of("BAS_HAKEM", "OYUNCU");
    private static final String DEFAULT_ROLE = "OYUNCU";
    private static final int DEFAULT_ELO = 1200;

    private final KullaniciRepository kullaniciRepository;

    @Transactional(readOnly = true)
    public List<KullaniciResponse> getUsers(String rol) {
        List<Kullanici> users;
        if (rol == null || rol.isBlank()) {
            users = kullaniciRepository.findAllByOrderByEloPuaniDescAdSoyadAsc();
        } else {
            String normalizedRole = normalizeAndValidateRole(rol);
            users = kullaniciRepository.findByRolOrderByEloPuaniDescAdSoyadAsc(normalizedRole);
        }
        return users.stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public KullaniciResponse createUser(KullaniciCreateRequest request) {
        String kullaniciAdi = request.kullaniciAdi().trim();
        if (kullaniciRepository.existsByKullaniciAdiIgnoreCase(kullaniciAdi)) {
            throw new ConflictException("Bu kullanici adi zaten kullaniliyor: " + kullaniciAdi);
        }

        String normalizedRole = (request.rol() == null || request.rol().isBlank())
                ? DEFAULT_ROLE
                : normalizeAndValidateRole(request.rol());

        Integer eloPuani = request.eloPuani() != null ? request.eloPuani() : DEFAULT_ELO;

        Kullanici kullanici = Kullanici.builder()
                .kullaniciAdi(kullaniciAdi)
                .sifreHash(request.sifre())
                .adSoyad(request.adSoyad().trim())
                .rol(normalizedRole)
                .eloPuani(eloPuani)
                .build();

        Kullanici saved = kullaniciRepository.save(kullanici);
        return toResponse(saved);
    }

    private String normalizeAndValidateRole(String rol) {
        String normalized = rol.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(normalized)) {
            throw new BusinessRuleException(
                    "Gecersiz rol: '" + rol
                            + "'. Veritabani semasina (01_schema.sql) gore gecerli roller: BAS_HAKEM, OYUNCU."
            );
        }
        return normalized;
    }

    private KullaniciResponse toResponse(Kullanici kullanici) {
        return new KullaniciResponse(
                kullanici.getKullaniciId(),
                kullanici.getKullaniciAdi(),
                kullanici.getAdSoyad(),
                kullanici.getRol(),
                kullanici.getEloPuani()
        );
    }
}
