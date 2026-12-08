package com.zug.service;

import com.zug.dto.TurnuvaCreateRequest;
import com.zug.dto.TurnuvaDetailResponse;
import com.zug.dto.TurnuvaStatusUpdateRequest;
import com.zug.dto.TurnuvaSummaryResponse;
import com.zug.entity.Tur;
import com.zug.entity.Turnuva;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ResourceNotFoundException;
import com.zug.repository.MasaRepository;
import com.zug.repository.TurRepository;
import com.zug.repository.TurnuvaKatilimciRepository;
import com.zug.repository.TurnuvaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TurnuvaService {

    private static final Set<String> VALID_TOURNAMENT_TYPES = Set.of("ISVICRE", "ELEME", "DONER");
    private static final Set<String> VALID_TOURNAMENT_STATUSES = Set.of("HAZIRLIK", "DEVAM", "BITTI");
    private static final String DEFAULT_STATUS = "HAZIRLIK";

    private final TurnuvaRepository turnuvaRepository;
    private final TurnuvaKatilimciRepository katilimciRepository;
    private final TurRepository turRepository;
    private final MasaRepository masaRepository;

    @Transactional(readOnly = true)
    public List<TurnuvaSummaryResponse> getAllTournaments() {
        return turnuvaRepository.findAllByOrderByTurnuvaIdDesc().stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TurnuvaDetailResponse getTournamentById(Integer turnuvaId) {
        Turnuva turnuva = findTournamentOrThrow(turnuvaId);
        return toDetailResponse(turnuva);
    }

    @Transactional
    public TurnuvaDetailResponse createTournament(TurnuvaCreateRequest request) {
        String normalizedType = request.turnuvaTipi().trim().toUpperCase(Locale.ROOT);
        if (!VALID_TOURNAMENT_TYPES.contains(normalizedType)) {
            throw new BusinessRuleException(
                    "Gecersiz turnuva tipi: '" + request.turnuvaTipi()
                            + "'. Gecerli degerler: ISVICRE, ELEME, DONER."
            );
        }

        Turnuva turnuva = Turnuva.builder()
                .turnuvaAdi(request.turnuvaAdi().trim())
                .turnuvaTipi(normalizedType)
                .toplamTurSayisi(request.toplamTurSayisi())
                .durum(DEFAULT_STATUS)
                .build();

        Turnuva saved = turnuvaRepository.save(turnuva);
        return toDetailResponse(saved);
    }

    @Transactional
    public TurnuvaDetailResponse updateTournamentStatus(Integer turnuvaId, TurnuvaStatusUpdateRequest request) {
        Turnuva turnuva = findTournamentOrThrow(turnuvaId);

        String normalizedStatus = request.durum().trim().toUpperCase(Locale.ROOT);
        if (!VALID_TOURNAMENT_STATUSES.contains(normalizedStatus)) {
            throw new BusinessRuleException(
                    "Gecersiz turnuva durumu: '" + request.durum()
                            + "'. Veritabani semasina (01_schema.sql) gore gecerli degerler: HAZIRLIK, DEVAM, BITTI."
            );
        }

        turnuva.setDurum(normalizedStatus);
        Turnuva saved = turnuvaRepository.save(turnuva);
        return toDetailResponse(saved);
    }

    private Turnuva findTournamentOrThrow(Integer turnuvaId) {
        return turnuvaRepository.findById(turnuvaId)
                .orElseThrow(() -> new ResourceNotFoundException("Turnuva bulunamadi: id=" + turnuvaId));
    }

    private TurnuvaSummaryResponse toSummaryResponse(Turnuva turnuva) {
        Integer id = turnuva.getTurnuvaId();
        long totalParticipants = katilimciRepository.countByIdTurnuvaId(id);
        long activeParticipants = katilimciRepository.countByIdTurnuvaIdAndAktifTrue(id);
        int currentRoundNo = turRepository.findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(id)
                .map(Tur::getTurNo)
                .orElse(0);

        return new TurnuvaSummaryResponse(
                id,
                turnuva.getTurnuvaAdi(),
                turnuva.getTurnuvaTipi(),
                turnuva.getToplamTurSayisi(),
                turnuva.getDurum(),
                totalParticipants,
                activeParticipants,
                currentRoundNo
        );
    }

    private TurnuvaDetailResponse toDetailResponse(Turnuva turnuva) {
        Integer id = turnuva.getTurnuvaId();
        long totalParticipants = katilimciRepository.countByIdTurnuvaId(id);
        long activeParticipants = katilimciRepository.countByIdTurnuvaIdAndAktifTrue(id);
        long createdRounds = turRepository.countByTurnuvaTurnuvaId(id);
        int currentRoundNo = turRepository.findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(id)
                .map(Tur::getTurNo)
                .orElse(0);

        long musaitMasa = masaRepository.countByDurum("MUSAIT");
        long doluMasa = masaRepository.countByDurum("DOLU");
        long bakimdaMasa = masaRepository.countByDurum("BAKIMDA");
        long toplamMasa = musaitMasa + doluMasa + bakimdaMasa;

        return new TurnuvaDetailResponse(
                id,
                turnuva.getTurnuvaAdi(),
                turnuva.getTurnuvaTipi(),
                turnuva.getToplamTurSayisi(),
                turnuva.getDurum(),
                totalParticipants,
                activeParticipants,
                createdRounds,
                currentRoundNo,
                toplamMasa,
                musaitMasa,
                doluMasa,
                bakimdaMasa
        );
    }
}
