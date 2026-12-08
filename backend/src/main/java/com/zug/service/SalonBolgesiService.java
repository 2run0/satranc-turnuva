package com.zug.service;

import com.zug.dto.MasaCreateRequest;
import com.zug.dto.MasaResponse;
import com.zug.dto.SalonBolgesiCreateRequest;
import com.zug.dto.SalonBolgesiResponse;
import com.zug.entity.Masa;
import com.zug.entity.SalonBolgesi;
import com.zug.exception.BusinessRuleException;
import com.zug.exception.ConflictException;
import com.zug.exception.ResourceNotFoundException;
import com.zug.repository.MasaRepository;
import com.zug.repository.SalonBolgesiRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SalonBolgesiService {

    private static final Set<String> VALID_BOARD_STATUSES = Set.of("MUSAIT", "DOLU", "BAKIMDA");
    private static final String DEFAULT_BOARD_STATUS = "MUSAIT";

    private final SalonBolgesiRepository bolgeRepository;
    private final MasaRepository masaRepository;

    @Transactional(readOnly = true)
    public List<SalonBolgesiResponse> getAllZones() {
        List<SalonBolgesi> zones = bolgeRepository.findAllByOrderByBolgeAdiAsc();
        Map<Integer, List<Masa>> boardsByZoneId = masaRepository
                .findAllWithBolgeOrderByBolgeAdiAscMasaNoAsc()
                .stream()
                .collect(Collectors.groupingBy(m -> m.getBolge().getBolgeId()));

        return zones.stream()
                .map(zone -> toZoneResponse(zone, boardsByZoneId.getOrDefault(zone.getBolgeId(), Collections.emptyList())))
                .toList();
    }

    @Transactional
    public SalonBolgesiResponse createZone(SalonBolgesiCreateRequest request) {
        String bolgeAdi = request.bolgeAdi().trim();
        if (bolgeRepository.existsByBolgeAdiIgnoreCase(bolgeAdi)) {
            throw new ConflictException("Bu salon bolgesi adi zaten mevcut: " + bolgeAdi);
        }

        String aciklama = (request.aciklama() == null || request.aciklama().isBlank())
                ? null
                : request.aciklama().trim();

        SalonBolgesi zone = SalonBolgesi.builder()
                .bolgeAdi(bolgeAdi)
                .aciklama(aciklama)
                .build();

        SalonBolgesi savedZone = bolgeRepository.save(zone);

        List<Masa> createdBoards = new ArrayList<>();
        if (request.masaSayisi() != null && request.masaSayisi() > 0) {
            for (int masaNo = 1; masaNo <= request.masaSayisi(); masaNo++) {
                createdBoards.add(Masa.builder()
                        .bolge(savedZone)
                        .masaNo(masaNo)
                        .durum(DEFAULT_BOARD_STATUS)
                        .build());
            }
            createdBoards = masaRepository.saveAll(createdBoards);
        }

        return toZoneResponse(savedZone, createdBoards);
    }

    @Transactional
    public MasaResponse addBoardToZone(Integer bolgeId, MasaCreateRequest request) {
        SalonBolgesi zone = bolgeRepository.findById(bolgeId)
                .orElseThrow(() -> new ResourceNotFoundException("Salon bolgesi bulunamadi: id=" + bolgeId));

        Integer masaNo;
        if (request != null && request.masaNo() != null) {
            masaNo = request.masaNo();
            if (masaRepository.existsByBolgeBolgeIdAndMasaNo(bolgeId, masaNo)) {
                throw new ConflictException(
                        "Bu bolgede " + masaNo + " numarali masa zaten mevcut (bolgeId=" + bolgeId + ")."
                );
            }
        } else {
            masaNo = masaRepository.findTopByBolgeBolgeIdOrderByMasaNoDesc(bolgeId)
                    .map(masa -> masa.getMasaNo() + 1)
                    .orElse(1);
        }

        String durum = DEFAULT_BOARD_STATUS;
        if (request != null && request.durum() != null && !request.durum().isBlank()) {
            durum = request.durum().trim().toUpperCase(Locale.ROOT);
            if (!VALID_BOARD_STATUSES.contains(durum)) {
                throw new BusinessRuleException(
                        "Gecersiz masa durumu: '" + request.durum()
                                + "'. Gecerli degerler: MUSAIT, DOLU, BAKIMDA."
                );
            }
        }

        Masa masa = Masa.builder()
                .bolge(zone)
                .masaNo(masaNo)
                .durum(durum)
                .build();

        Masa saved = masaRepository.save(masa);
        return toBoardResponse(saved, zone);
    }

    private SalonBolgesiResponse toZoneResponse(SalonBolgesi zone, List<Masa> boards) {
        int musait = 0;
        int dolu = 0;
        int bakimda = 0;

        List<MasaResponse> boardResponses = new ArrayList<>(boards.size());
        for (Masa masa : boards) {
            switch (masa.getDurum()) {
                case "MUSAIT" -> musait++;
                case "DOLU" -> dolu++;
                case "BAKIMDA" -> bakimda++;
                default -> {
                }
            }
            boardResponses.add(toBoardResponse(masa, zone));
        }

        return new SalonBolgesiResponse(
                zone.getBolgeId(),
                zone.getBolgeAdi(),
                zone.getAciklama(),
                boards.size(),
                musait,
                dolu,
                bakimda,
                boardResponses
        );
    }

    private MasaResponse toBoardResponse(Masa masa, SalonBolgesi zone) {
        return new MasaResponse(
                masa.getMasaId(),
                zone.getBolgeId(),
                zone.getBolgeAdi(),
                masa.getMasaNo(),
                masa.getDurum()
        );
    }
}
