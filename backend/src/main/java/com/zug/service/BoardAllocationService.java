package com.zug.service;

import com.zug.entity.Masa;
import com.zug.exception.BusinessRuleException;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class BoardAllocationService {

    private static final String AVAILABLE_STATUS = "MUSAIT";

    public List<Masa> allocateBoards(int requiredMatchCount, List<Masa> candidateBoards) {
        if (requiredMatchCount <= 0) {
            return List.of();
        }

        List<Masa> availableSorted = candidateBoards.stream()
                .filter(masa -> AVAILABLE_STATUS.equals(masa.getDurum()))
                .sorted(Comparator
                        .comparingInt((Masa m) -> m.getBolge().getBolgeId())
                        .thenComparingInt(Masa::getMasaNo))
                .toList();

        if (availableSorted.size() < requiredMatchCount) {
            throw new BusinessRuleException(
                    "Yeterli musait masa bulunamadi. Gerekli masa: " + requiredMatchCount
                            + ", musait masa: " + availableSorted.size() + "."
            );
        }

        return availableSorted.subList(0, requiredMatchCount);
    }
}
