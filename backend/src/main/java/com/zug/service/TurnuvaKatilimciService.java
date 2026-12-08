package com.zug.service;

import com.zug.dto.KatilimciAddRequest;
import com.zug.dto.KatilimciResponse;
import com.zug.dto.KatilimciStatusUpdateRequest;
import com.zug.entity.Kullanici;
import com.zug.entity.Turnuva;
import com.zug.entity.TurnuvaKatilimci;
import com.zug.entity.TurnuvaKatilimciId;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
import com.zug.exception.ResourceNotFoundException;
import com.zug.repository.KullaniciRepository;
import com.zug.repository.TurnuvaKatilimciRepository;
import com.zug.repository.TurnuvaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TurnuvaKatilimciService {

    private static final String PLAYER_ROLE = "OYUNCU";

    private final TurnuvaRepository turnuvaRepository;
    private final KullaniciRepository kullaniciRepository;
    private final TurnuvaKatilimciRepository katilimciRepository;

    @Transactional(readOnly = true)
    public List<KatilimciResponse> getParticipants(Integer turnuvaId) {
        ensureTournamentExists(turnuvaId);
        return katilimciRepository.findByTurnuvaIdWithKullanici(turnuvaId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public KatilimciResponse addParticipant(Integer turnuvaId, KatilimciAddRequest request) {
        Turnuva turnuva = turnuvaRepository.findById(turnuvaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId));

        Kullanici kullanici = kullaniciRepository.findById(request.kullaniciId())
                .orElseThrow(() -> new ResourceNotFoundException("Kullanici bulunamadi: id=" + request.kullaniciId()));

        if (!PLAYER_ROLE.equals(kullanici.getRol())) {
            throw new BusinessRuleException(
                    "Sadece OYUNCU rolundeki kullanicilar turnuvaya katilimci olarak eklenebilir."
            );
        }

        if (katilimciRepository.existsByIdTurnuvaIdAndIdKullaniciId(turnuvaId, kullanici.getKullaniciId())) {
            throw new ConflictException(
                    "Kullanici (id=" + kullanici.getKullaniciId() + ") bu turnuvaya zaten kayitli."
            );
        }

        Integer baslangicElo = request.baslangicElo() != null
                ? request.baslangicElo()
                : kullanici.getEloPuani();

        TurnuvaKatilimci katilimci = TurnuvaKatilimci.builder()
                .id(new TurnuvaKatilimciId(turnuvaId, kullanici.getKullaniciId()))
                .turnuva(turnuva)
                .kullanici(kullanici)
                .aktif(true)
                .baslangicElo(baslangicElo)
                .build();

        TurnuvaKatilimci saved = katilimciRepository.save(katilimci);
        return toResponse(saved);
    }

    @Transactional
    public KatilimciResponse updateParticipantStatus(
            Integer turnuvaId,
            Integer kullaniciId,
            KatilimciStatusUpdateRequest request
    ) {
        ensureTournamentExists(turnuvaId);

        TurnuvaKatilimci katilimci = katilimciRepository
                .findByTurnuvaIdAndKullaniciIdWithKullanici(turnuvaId, kullaniciId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Turnuva katilimcisi bulunamadi: turnuvaId=" + turnuvaId + ", kullaniciId=" + kullaniciId
                ));

        katilimci.setAktif(request.aktif());
        TurnuvaKatilimci saved = katilimciRepository.save(katilimci);
        return toResponse(saved);
    }

    private void ensureTournamentExists(Integer turnuvaId) {
        if (!turnuvaRepository.existsById(turnuvaId)) {
            throw new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId);
        }
    }

    private KatilimciResponse toResponse(TurnuvaKatilimci tk) {
        Kullanici k = tk.getKullanici();
        return new KatilimciResponse(
                tk.getId().getTurnuvaId(),
                k.getKullaniciId(),
                k.getKullaniciAdi(),
                k.getAdSoyad(),
                k.getEloPuani(),
                tk.getBaslangicElo(),
                tk.getAktif()
        );
    }
}
