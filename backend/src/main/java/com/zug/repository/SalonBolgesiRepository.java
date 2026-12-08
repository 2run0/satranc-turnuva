package com.zug.repository;

import com.zug.entity.SalonBolgesi;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalonBolgesiRepository extends JpaRepository<SalonBolgesi, Integer> {

    boolean existsByBolgeAdiIgnoreCase(String bolgeAdi);

    Optional<SalonBolgesi> findByBolgeAdiIgnoreCase(String bolgeAdi);

    List<SalonBolgesi> findAllByOrderByBolgeAdiAsc();
}
