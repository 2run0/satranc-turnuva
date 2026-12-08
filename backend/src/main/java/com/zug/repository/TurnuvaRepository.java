package com.zug.repository;

import com.zug.entity.Turnuva;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TurnuvaRepository extends JpaRepository<Turnuva, Integer> {

    List<Turnuva> findAllByOrderByTurnuvaIdDesc();
}
