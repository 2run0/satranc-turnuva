package com.zug.repository;

import com.zug.entity.Masa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MasaRepository extends JpaRepository<Masa, Integer> {

    List<Masa> findByBolgeBolgeIdOrderByMasaNoAsc(Integer bolgeId);

    @Query("SELECT m FROM Masa m JOIN FETCH m.bolge ORDER BY m.bolge.bolgeAdi ASC, m.masaNo ASC")
    List<Masa> findAllWithBolgeOrderByBolgeAdiAscMasaNoAsc();

    @Query("SELECT m FROM Masa m JOIN FETCH m.bolge WHERE m.durum = 'MUSAIT' ORDER BY m.bolge.bolgeId ASC, m.masaNo ASC")
    List<Masa> findAvailableBoardsOrderByBolgeIdAscMasaNoAsc();

    boolean existsByBolgeBolgeIdAndMasaNo(Integer bolgeId, Integer masaNo);

    long countByDurum(String durum);

    long countByBolgeBolgeIdAndDurum(Integer bolgeId, String durum);

    Optional<Masa> findTopByBolgeBolgeIdOrderByMasaNoDesc(Integer bolgeId);
}
