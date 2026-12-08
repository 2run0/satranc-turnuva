package com.zug.repository;

import com.zug.entity.TurnuvaKatilimci;
import com.zug.entity.TurnuvaKatilimciId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TurnuvaKatilimciRepository extends JpaRepository<TurnuvaKatilimci, TurnuvaKatilimciId> {

    @Query("""
            SELECT tk FROM TurnuvaKatilimci tk
            JOIN FETCH tk.kullanici
            WHERE tk.id.turnuvaId = :turnuvaId
            ORDER BY tk.baslangicElo DESC NULLS LAST, tk.kullanici.adSoyad ASC
            """)
    List<TurnuvaKatilimci> findByTurnuvaIdWithKullanici(@Param("turnuvaId") Integer turnuvaId);

    @Query("""
            SELECT tk FROM TurnuvaKatilimci tk
            JOIN FETCH tk.kullanici
            WHERE tk.id.turnuvaId = :turnuvaId AND tk.id.kullaniciId = :kullaniciId
            """)
    Optional<TurnuvaKatilimci> findByTurnuvaIdAndKullaniciIdWithKullanici(
            @Param("turnuvaId") Integer turnuvaId,
            @Param("kullaniciId") Integer kullaniciId
    );

    long countByIdTurnuvaId(Integer turnuvaId);

    long countByIdTurnuvaIdAndAktifTrue(Integer turnuvaId);

    boolean existsByIdTurnuvaIdAndIdKullaniciId(Integer turnuvaId, Integer kullaniciId);
}
