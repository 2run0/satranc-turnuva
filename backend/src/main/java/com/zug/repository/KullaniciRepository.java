package com.zug.repository;

import com.zug.entity.Kullanici;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface KullaniciRepository extends JpaRepository<Kullanici, Integer> {

    Optional<Kullanici> findByKullaniciAdi(String kullaniciAdi);

    Optional<Kullanici> findByKullaniciAdiIgnoreCase(String kullaniciAdi);

    boolean existsByKullaniciAdiIgnoreCase(String kullaniciAdi);

    List<Kullanici> findByRolOrderByEloPuaniDescAdSoyadAsc(String rol);

    List<Kullanici> findAllByOrderByEloPuaniDescAdSoyadAsc();
}
