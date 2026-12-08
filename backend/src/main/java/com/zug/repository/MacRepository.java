package com.zug.repository;

import com.zug.entity.Mac;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MacRepository extends JpaRepository<Mac, Integer> {

    List<Mac> findByTurTurIdOrderByMacIdAsc(Integer turId);

    List<Mac> findByTurTurnuvaTurnuvaIdOrderByTurTurNoAscMacIdAsc(Integer turnuvaId);

    long countByTurTurId(Integer turId);

    long countByTurTurIdAndOnayDurumu(Integer turId, String onayDurumu);

    long countByTurTurIdAndOnayDurumuNot(Integer turId, String onayDurumu);

    @Query("""
            SELECT m FROM Mac m
            JOIN FETCH m.tur t
            LEFT JOIN FETCH m.masa ms
            LEFT JOIN FETCH ms.bolge
            LEFT JOIN FETCH m.beyazOyuncu
            LEFT JOIN FETCH m.siyahOyuncu
            LEFT JOIN FETCH m.onaylayan
            WHERE t.turId = :turId
            ORDER BY CASE WHEN ms IS NULL THEN 1 ELSE 0 END ASC,
                     ms.bolge.bolgeId ASC,
                     ms.masaNo ASC,
                     m.macId ASC
            """)
    List<Mac> findByTurIdWithDetails(@Param("turId") Integer turId);

    @Query("""
            SELECT m FROM Mac m
            JOIN FETCH m.tur t
            LEFT JOIN FETCH m.masa ms
            LEFT JOIN FETCH ms.bolge
            LEFT JOIN FETCH m.beyazOyuncu
            LEFT JOIN FETCH m.siyahOyuncu
            LEFT JOIN FETCH m.onaylayan
            LEFT JOIN FETCH m.sonrakiMac
            WHERE t.turnuva.turnuvaId = :turnuvaId
            ORDER BY t.turNo ASC, m.macId ASC
            """)
    List<Mac> findByTurnuvaIdWithDetails(@Param("turnuvaId") Integer turnuvaId);

    @Query("""
            SELECT m FROM Mac m
            JOIN FETCH m.tur t
            LEFT JOIN FETCH m.masa ms
            LEFT JOIN FETCH ms.bolge
            LEFT JOIN FETCH m.beyazOyuncu
            LEFT JOIN FETCH m.siyahOyuncu
            LEFT JOIN FETCH m.onaylayan
            WHERE t.turnuva.turnuvaId = :turnuvaId
              AND m.onayDurumu <> 'ONAYLANDI'
            ORDER BY t.turNo ASC,
                     CASE WHEN ms IS NULL THEN 1 ELSE 0 END ASC,
                     ms.bolge.bolgeId ASC,
                     ms.masaNo ASC,
                     m.macId ASC
            """)
    List<Mac> findPendingByTurnuvaIdWithDetails(@Param("turnuvaId") Integer turnuvaId);

    @Query("""
            SELECT m FROM Mac m
            JOIN FETCH m.tur t
            JOIN FETCH t.turnuva
            LEFT JOIN FETCH m.masa ms
            LEFT JOIN FETCH ms.bolge
            LEFT JOIN FETCH m.beyazOyuncu
            LEFT JOIN FETCH m.siyahOyuncu
            LEFT JOIN FETCH m.onaylayan
            LEFT JOIN FETCH m.sonrakiMac sm
            LEFT JOIN FETCH sm.tur
            LEFT JOIN FETCH sm.masa smMs
            LEFT JOIN FETCH smMs.bolge
            LEFT JOIN FETCH sm.beyazOyuncu
            LEFT JOIN FETCH sm.siyahOyuncu
            WHERE m.macId = :macId
            """)
    Optional<Mac> findByIdWithDetails(@Param("macId") Integer macId);
}
