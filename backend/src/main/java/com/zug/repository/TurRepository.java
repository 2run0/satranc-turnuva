package com.zug.repository;

import com.zug.entity.Tur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurRepository extends JpaRepository<Tur, Integer> {

    List<Tur> findByTurnuvaTurnuvaIdOrderByTurNoAsc(Integer turnuvaId);

    Optional<Tur> findByTurnuvaTurnuvaIdAndTurNo(Integer turnuvaId, Integer turNo);

    Optional<Tur> findTopByTurnuvaTurnuvaIdOrderByTurNoDesc(Integer turnuvaId);

    long countByTurnuvaTurnuvaId(Integer turnuvaId);
}
