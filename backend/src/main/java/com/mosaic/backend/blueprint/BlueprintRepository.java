package com.mosaic.backend.blueprint;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BlueprintRepository extends JpaRepository<Blueprint, Long> {

    List<Blueprint> findAllByOrderByNameAsc();

    Optional<Blueprint> findByCode(String code);
}