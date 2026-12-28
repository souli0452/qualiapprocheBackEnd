package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.SerieNumeroPI;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SerieNumeroPIRepository extends JpaRepository<SerieNumeroPI, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PipSerieNumero s WHERE s.cle = :cle")
    Optional<SerieNumeroPI> trouverAvecVerrou(@Param("cle") String cle);
}
